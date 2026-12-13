package streetlight.web.model

import kampfire.model.Tap
import kampfire.model.toDataOr
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.ChordQuality
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.TrackType
import streetlight.model.music.toMidi
import streetlight.model.music.text.isInScale
import streetlight.model.music.Interval
import streetlight.model.music.MelodyType
import streetlight.model.music.Phrase
import streetlight.model.music.analysis.ListenedNote
import streetlight.model.music.analysis.listenBeatsOf
import streetlight.model.music.analysis.listenStartOf
import streetlight.model.music.analysis.listenedNotesOf
import streetlight.model.music.analysis.withListenedNotes
import streetlight.model.music.text.snapMidi
import streetlight.model.music.ui.MusicSource
import streetlight.web.utility.ZipContent
import streetlight.web.utility.debugDump

/**
 * Listens through the shared recorder of [audio] for the notes of the phrase in [phraseState], sung or played from
 * where it takes them next, [Phrase.listenStartOf]. [player] leads in with the measure before, the chords of the music
 * in [sourceState] and the phrase's own notes, under a click [tones] keeps at its tempo; an empty phrase leads in with a
 * measure of the chord at its downbeat instead, and listens from the measure before it, for a pickup. The notes are
 * snapped as [config] sets, and listening stops itself once the music passes what the phrase can take within
 * [maxLengthState].
 */
class NoteListener(
    private val scope: CoroutineScope,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val player: MusicPlayer,
    private val config: MusicConfig,
    private val sourceState: Tap<MusicSource?>,
    private val phraseState: Tap<Phrase?>,
    private val maxLengthState: Tap<Beats?>,
) {
    private val state = storeOf(NoteListenerState())

    val phaseState = state.tapOf { it.phase }
    val notesState = state.tapOf { it.notes }

    private var analyzer: MusicAnalyzer? = null
    private var captured: CapturedPcm? = null
    private var clickJob: Job? = null

    /** Starts listening afresh, clearing the notes, or stops while listening. */
    fun toggleRecord() {
        if (state.now.phase == ListenPhase.Recording) scope.launch { stop() } else start()
    }

    /** Clears the notes and returns to idle. */
    fun clear() {
        analyzer = null
        captured = null
        state.set { NoteListenerState() }
    }

    /** The phrase with the notes listened for added, or `null` without a phrase or notes. */
    fun phraseWithNotes(): Phrase? {
        val phrase = phraseState.now ?: return null
        val source = sourceState.now ?: return null
        val notes = state.now.notes.takeIf { it.isNotEmpty() } ?: return null
        return phrase.withListenedNotes(notes, source.time.measure, source.key, maxLengthState.now)
    }

    private fun start() {
        val source = sourceState.now ?: return
        val phrase = phraseState.now ?: return
        if (audio.recorder.isRecordingState.now) return
        val listening = MusicAnalyzer(audio.sampleRate)
        analyzer = listening
        captured = null
        var readFrames = 0
        state.set { NoteListenerState(phase = ListenPhase.Recording) }
        scope.launch {
            audio.recorder.start { block ->
                listening.add(block)
                if (listening.frames.size - readFrames < READ_FRAMES) return@start
                readFrames = listening.frames.size
                read(source)
            }
            val measureTicks = source.time.measure.ticks
            val measureSeconds = measureTicks * source.secondsPerTick
            val startTick = phrase.listenStartOf(source.time.measure)
            val isEmpty = startTick < 0
            // the measure before the start leads in: the guide chord on an empty phrase, or the music played on
            val leadTick = startTick - measureTicks
            val zeroClock = leadIn(source, leadTick)
            fun clockOf(tick: Int) = zeroClock + tick * source.secondsPerTick
            if (isEmpty) tones.playNotes(guideMidisOf(source), clockOf(leadTick), measureSeconds)
            state.set { copy(startClock = clockOf(startTick)) }
            clickJob = scope.launch { keepClicks(source, clockOf(if (isEmpty) startTick else leadTick)) }
        }
    }

    /**
     * Plays the chords and the phrase of [source] from [leadTick], and gives the clock at its tick 0: the player's, or
     * one of its own when there is nothing to play.
     */
    private fun leadIn(source: MusicSource, leadTick: Int): Double {
        val chordTrackId = source.chordTrack?.trackId
        val plan = source.musicPlanOf(listOfNotNull(chordTrackId, source.target.trackId), emptyMap())
            ?: return audio.clockSeconds + START_SECONDS - leadTick * source.secondsPerTick
        player.play(plan, leadTick * source.secondsPerTick)
        return audio.clockSeconds - player.readSeconds()
    }

    private suspend fun stop() {
        clickJob?.cancel()
        player.stop()
        tones.stop()
        sourceState.now?.let { read(it) }
        captured = audio.recorder.stop()
        state.set { copy(phase = ListenPhase.Recorded) }
    }

    /** The seconds into the recording begun at [captureClock] where the clock's [startClock] arrives. */
    // what sounds on the clock arrives in the recording a round trip later
    private fun startSecondsOf(startClock: Double, captureClock: Double) =
        startClock + (audio.latencySecondsState.now ?: 0.0) - captureClock

    /** Hands the viewer the recording and what was read from it as a debug dump, once a recording is kept. */
    fun dumpZip() {
        val listening = analyzer ?: return
        val capture = captured ?: return
        val source = sourceState.now ?: return
        val startClock = state.now.startClock ?: return
        scope.launch {
            val audioBytes = encodeOggOpus(capture.pcm).toDataOr { return@launch }
            val dump = listenDumpOf(
                source = source,
                listening = listening,
                notes = state.now.notes,
                startClock = startClock,
                captureClock = capture.startClock,
                latencySeconds = audio.latencySecondsState.now,
                startSeconds = startSecondsOf(startClock, capture.startClock),
                quietRms = listening.loudRms * QUIET_SHARE,
                range = listenRangeOf(source),
                config = config,
            )
            debugDump("listener", listOf(
                ZipContent("audio.ogg", audioBytes),
                ZipContent("listen.json", Json.encodeToString(dump).encodeToByteArray()),
            ))
        }
    }

    /** Schedules the click's pulses a little ahead of the clock from [firstClock], each measure's first accented. */
    private suspend fun keepClicks(source: MusicSource, firstClock: Double) {
        val pulseSeconds = source.time.pulse.ticks * source.secondsPerTick
        val pulsesPerMeasure = source.time.measure.ticks / source.time.pulse.ticks
        var pulse = 0
        while (true) {
            while (firstClock + pulse * pulseSeconds < audio.clockSeconds + AHEAD_SECONDS) {
                tones.click(firstClock + pulse * pulseSeconds, accent = pulse % pulsesPerMeasure == 0)
                pulse++
            }
            delay(CLICK_POLL_MILLIS)
        }
    }

    /** Reads the notes so far, and stops once the music has passed what the phrase can take. */
    private fun read(source: MusicSource) {
        val listening = analyzer ?: return
        val captureClock = audio.recorder.liveStartClock ?: return
        val startClock = state.now.startClock ?: return
        val pitchSnap = config.pitchSnapState.now
        val notes = listenedNotesOf(
            line = listening.melodyLineOf(listening.loudRms * QUIET_SHARE, listenRangeOf(source)),
            onsetSeconds = listening.onsets,
            startSeconds = startSecondsOf(startClock, captureClock),
            secondsPerTick = source.secondsPerTick,
            snapTicks = config.timeSnapState.now.beats.ticks,
            snapMidi = { source.key.snapMidi(it, pitchSnap) },
        )
        state.set { copy(notes = notes) }
        val beats = phraseState.now?.listenBeatsOf(source.time.measure, maxLengthState.now) ?: return
        val listenedTicks = (audio.clockSeconds - startClock) / source.secondsPerTick
        if (listenedTicks > beats.ticks && state.now.phase == ListenPhase.Recording) scope.launch { stop() }
    }
}

data class NoteListenerState(
    val phase: ListenPhase = ListenPhase.Idle,
    val notes: List<ListenedNote> = emptyList(),
    /** The audio clock where listening starts, `null` before it is set. */
    val startClock: Double? = null,
)

/** The chord track accompanying the target of this source, `null` for none. */
private val MusicSource.chordTrack
    get() = tracks.firstOrNull { it.trackType == TrackType.Chords && it.trackId != target.trackId }

/**
 * The keys of the chord sounding at the downbeat of [source] as the player sounds it, capos applied, or the tonic triad
 * of its key, raised by its capo, without one.
 */
private fun guideMidisOf(source: MusicSource): List<Int> {
    val chordTrackId = source.chordTrack?.trackId
    val downbeatTone = chordTrackId?.let { source.musicTonesOf(listOf(it)) }?.flatMap { it.tones }
        ?.filterIsInstance<NoteTone>()?.firstOrNull { it.startTick <= 0 && 0 < it.endTick }
    return downbeatTone?.midi ?: source.key.tonicTriadMidis().map { it + (source.capo ?: 0) }
}

/** The keys of the triad on this key's tonic, minor where the scale's third is. */
private fun Key.tonicTriadMidis(): List<Int> {
    val quality = if (isInScale(Interval(MAJOR_THIRD).toMidi(this))) ChordQuality.Major else ChordQuality.Minor
    return Chord(Chroma.of(0), quality, null, null, emptySet(), emptySet(), null).toMidi(this)
}

/**
 * The keys a note may be listened for at in the music of [source]: the octave up from the tonic near middle C, two
 * octaves lower for a bass, and an octave more on each side.
 */
private fun listenRangeOf(source: MusicSource): IntRange {
    val octaves = if (source.targetTrack?.melodyType == MelodyType.Bass) BASS_OCTAVES else 0
    val tonic = Interval(octaves * OCTAVE_KEYS).toMidi(source.key)
    return tonic - OCTAVE_KEYS..tonic + 2 * OCTAVE_KEYS
}

private const val QUIET_SHARE = 0.2
private const val READ_FRAMES = 8
private const val START_SECONDS = 0.1
private const val AHEAD_SECONDS = 0.5
private const val CLICK_POLL_MILLIS = 100L
private const val OCTAVE_KEYS = 12
private const val BASS_OCTAVES = -2
private const val MAJOR_THIRD = 4
