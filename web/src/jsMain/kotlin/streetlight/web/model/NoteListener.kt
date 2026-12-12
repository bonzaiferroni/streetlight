package streetlight.web.model

import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import streetlight.model.music.Beats
import streetlight.model.music.Interval
import streetlight.model.music.MelodyType
import streetlight.model.music.Phrase
import streetlight.model.music.analysis.ListenedNote
import streetlight.model.music.analysis.listenBeatsOf
import streetlight.model.music.analysis.listenedNotesOf
import streetlight.model.music.analysis.withListenedNotes
import streetlight.model.music.text.snapMidi
import streetlight.model.music.ui.MusicSource

/**
 * Listens through the shared recorder of [audio] for the notes of the phrase in [phraseState], sung or played against
 * a click [tones] keeps at the tempo of the music in [sourceState], from its first downbeat at the press with no
 * lead-in. The notes are snapped as [config] sets, and listening stops itself once the click passes what the phrase can
 * take within [maxLengthState].
 */
class NoteListener(
    private val scope: CoroutineScope,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val config: MusicConfig,
    private val sourceState: Tap<MusicSource?>,
    private val phraseState: Tap<Phrase?>,
    private val maxLengthState: Tap<Beats?>,
) {
    private val state = storeOf(NoteListenerState())

    val phaseState = state.tapOf { it.phase }
    val notesState = state.tapOf { it.notes }

    private var analyzer: MusicAnalyzer? = null
    private var clickJob: Job? = null

    /** Starts listening afresh, clearing the notes, or stops while listening. */
    fun toggleRecord() {
        if (state.now.phase == ListenPhase.Recording) scope.launch { stop() } else start()
    }

    /** Clears the notes and returns to idle. */
    fun clear() = state.set { NoteListenerState() }

    /** The phrase with the notes listened for added, or `null` without a phrase or notes. */
    fun phraseWithNotes(): Phrase? {
        val phrase = phraseState.now ?: return null
        val source = sourceState.now ?: return null
        val notes = state.now.notes.takeIf { it.isNotEmpty() } ?: return null
        return phrase.withListenedNotes(notes, source.time.measure, source.key, maxLengthState.now)
    }

    private fun start() {
        val source = sourceState.now ?: return
        if (audio.recorder.isRecordingState.now) return
        val listening = MusicAnalyzer(audio.sampleRate)
        analyzer = listening
        var readFrames = 0
        state.set { NoteListenerState(phase = ListenPhase.Recording) }
        scope.launch {
            audio.recorder.start { block ->
                listening.add(block)
                if (listening.frames.size - readFrames < READ_FRAMES) return@start
                readFrames = listening.frames.size
                read(source)
            }
            val downbeatClock = audio.clockSeconds + START_SECONDS
            state.set { copy(downbeatClock = downbeatClock) }
            clickJob = scope.launch { keepClicks(source, downbeatClock) }
        }
    }

    private suspend fun stop() {
        clickJob?.cancel()
        tones.stop()
        sourceState.now?.let { read(it) }
        audio.recorder.stop()
        analyzer = null
        state.set { copy(phase = ListenPhase.Stopped) }
    }

    /** Schedules the click's pulses a little ahead of the clock from [downbeatClock], the downbeats accented. */
    private suspend fun keepClicks(source: MusicSource, downbeatClock: Double) {
        val pulseSeconds = source.time.pulse.ticks * source.secondsPerTick
        val pulsesPerMeasure = source.time.measure.ticks / source.time.pulse.ticks
        var pulse = 0
        while (true) {
            while (downbeatClock + pulse * pulseSeconds < audio.clockSeconds + AHEAD_SECONDS) {
                tones.click(downbeatClock + pulse * pulseSeconds, accent = pulse % pulsesPerMeasure == 0)
                pulse++
            }
            delay(CLICK_POLL_MILLIS)
        }
    }

    /** Reads the notes so far, and stops once the click has passed what the phrase can take. */
    private fun read(source: MusicSource) {
        val listening = analyzer ?: return
        val startClock = audio.recorder.liveStartClock ?: return
        val downbeatClock = state.now.downbeatClock ?: return
        val latency = audio.latencySecondsState.now ?: 0.0
        val pitchSnap = config.pitchSnapState.now
        val notes = listenedNotesOf(
            line = listening.melodyLineOf(listening.loudRms * QUIET_SHARE, listenRangeOf(source)),
            onsetSeconds = listening.onsets,
            // a click scheduled on the clock arrives in the recording a round trip later
            downbeatSeconds = downbeatClock + latency - startClock,
            secondsPerTick = source.secondsPerTick,
            snapTicks = config.timeSnapState.now.beats.ticks,
            snapMidi = { source.key.snapMidi(it, pitchSnap) },
        )
        state.set { copy(notes = notes) }
        val first = notes.firstOrNull() ?: return
        val beats = phraseState.now?.listenBeatsOf(first.tick, source.time.measure, maxLengthState.now) ?: return
        val clickTick = (audio.clockSeconds - downbeatClock) / source.secondsPerTick
        if (clickTick > first.tick + beats.ticks && state.now.phase == ListenPhase.Recording) scope.launch { stop() }
    }
}

enum class ListenPhase { Idle, Recording, Stopped }

data class NoteListenerState(
    val phase: ListenPhase = ListenPhase.Idle,
    val notes: List<ListenedNote> = emptyList(),
    /** The audio clock at the click's first downbeat, `null` before it is set. */
    val downbeatClock: Double? = null,
)

/**
 * The keys a note may be listened for at in the music of [source]: the octave up from the tonic near middle C, two
 * octaves lower for a bass, and an octave more on each side.
 */
private fun listenRangeOf(source: MusicSource): IntRange {
    val octaves = if (source.tracks.firstOrNull()?.melodyType == MelodyType.Bass) BASS_OCTAVES else 0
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
