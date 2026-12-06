@file:OptIn(ExperimentalCoroutinesApi::class)

package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.MutableTap
import kampfire.model.Problem
import kampfire.model.handledTapOf
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.ClipType
import streetlight.model.music.ListenClip
import streetlight.model.music.Music
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ClipSection
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.music.analysis.heardMusicOf
import streetlight.model.music.freeTrackNameOf
import kotlin.math.roundToInt
import streetlight.model.music.analysis.ListenProgress
import streetlight.model.studio.StudioDb
import streetlight.web.utility.BackgroundProblem
import streetlight.web.utility.BackgroundWorker
import kotlin.time.Clock

/**
 * Listens to the reference clip [clipId] of the music of [host], or records one when `null`: a free take with no
 * lead-in or click, kept in [clipLibrary] and bound in [db] to the music as a [ListenClip]. Its analysis, saved on the
 * [ListenClip] and worked out by [worker] off the page's thread, listens for the tracks the user expects of it, guesses
 * its key, and its tempo and time, and tracks its beats, which [tones] can click along with it. A new recording becomes
 * the clip.
 */
class Listener(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    clipId: ClipId?,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val state = storeOf(ListenState(clipId = clipId))
    val phaseState = state.tapOf { it.phase }

    /** The clip listened to, or `null` before one is recorded. */
    val clipIdState = state.tapOf { it.clipId }

    /** The clip as bound to the music, with what the user expects of it and its analysis, or `null` before one. */
    val listenClipState = state.tapOf { it.listenClip }

    /** The step an analysis under way last ended, with what it has found so far, or `null` while none runs. */
    val progressState = state.tapOf { it.progress }

    /** The audio of the clip, once recorded or read, or `null` before. */
    val takeState = state.tapOf { it.take }

    /** Why the microphone would not start the last time it was asked, or `null` once it starts. */
    val micProblemState = state.tapOf { it.micProblem }

    // where the playing take began, on the context's clock and on the take
    private var playStartClock = 0.0
    private var playFromSeconds = 0.0

    /** Every key weighed by the clip's analysis, most certain first, or none before one. */
    val keyGuessesState = state.tapOf { it.listenClip?.analysis?.keyGuesses.orEmpty() }

    /** Every tempo weighed by the clip's analysis, most certain first, or none before one. */
    val tempoGuessesState = state.tapOf { it.listenClip?.analysis?.tempoGuesses.orEmpty() }

    /** The beats of the clip at its likeliest tempo, or `null` before an analysis tracks them. */
    val beatGridState = state.tapOf { it.listenClip?.analysis?.beatGrid }

    /** The sections heard on the clip's beats, in order, or none before an analysis hears them. */
    val sectionsState = state.tapOf { it.listenClip?.analysis?.sections.orEmpty() }

    /** The chord heard on each of the clip's beats, or none before an analysis hears them. */
    val chordsState = state.tapOf { it.listenClip?.analysis?.chords.orEmpty() }

    /** The notes of the clip's leading voice, or none before an analysis hears them. */
    val melodyState = state.tapOf { it.listenClip?.analysis?.melody.orEmpty() }

    /** The notes of the clip's bass line, or none before an analysis hears them. */
    val bassState = state.tapOf { it.listenClip?.analysis?.bass.orEmpty() }

    /** The groove of the drums in each of the clip's sections, or none before an analysis hears them. */
    val groovesState = state.tapOf { it.listenClip?.analysis?.grooves.orEmpty() }

    /** Whether the user expects the clip to hold chords, for its analysis to listen for. */
    val isChordsState = isTrackStateOf({ it.chords }) { copy(chords = it) }

    /** Whether the user expects the clip to hold a melody, for its analysis to listen for. */
    val isMelodyState = isTrackStateOf({ it.melody }) { copy(melody = it) }

    /** Whether the user expects the clip to hold a bass line, for its analysis to listen for. */
    val isBassState = isTrackStateOf({ it.bass }) { copy(bass = it) }

    /** Whether the user expects the clip to hold drums, for its analysis to listen for. */
    val isDrumsState = isTrackStateOf({ it.drums }) { copy(drums = it) }

    val isPlayingState = audio.player.isPlayingState

    /** The key guess the user picks, by its place among the guesses, the likeliest first. */
    val keyPickState = storeOf(0)

    /** The tempo guess the user picks, by its place among the guesses, the likeliest first. */
    val tempoPickState = storeOf(0)

    /** The section of the clip the user looks at, by its place in the clip. */
    val sectionPickState = storeOf(0)

    /** Whether applying what the clip was heard to hold adds its chords. */
    val isChordsAddedState = storeOf(true)

    /** Whether applying what the clip was heard to hold adds its melody. */
    val isMelodyAddedState = storeOf(true)

    /** Whether applying what the clip was heard to hold adds its bass line. */
    val isBassAddedState = storeOf(true)

    /** Whether applying what the clip was heard to hold adds its drums. */
    val isDrumsAddedState = storeOf(true)

    init {
        scope.launch {
            state.flow.map { it.clipId }
                .distinctUntilChanged()
                .flatMapLatest { id -> id?.let { db.listenClip.flowListenClip(it) } ?: flowOf(null) }
                .collect { listenClip -> state.update { it.copy(listenClip = listenClip) } }
        }
    }

    /** Starts a recording, or stops the one under way and keeps it. */
    fun toggleRecording() {
        when (state.now.phase) {
            ListenPhase.Idle -> scope.launch { start() }
            ListenPhase.Recording -> scope.launch { stop() }
            ListenPhase.Saving, ListenPhase.Analyzing -> Unit
        }
    }

    /**
     * Plays the clip, clicking each beat of [grid] when [withClicks], downbeats louder, or stops it while it plays. The
     * grid is the one its analysis tracked unless another is given.
     */
    fun togglePlayback(withClicks: Boolean = false, grid: BeatGrid? = beatGridState.now) {
        if (isPlayingState.now) {
            tones.stop()
            return audio.player.stop()
        }
        play(fromSeconds = 0.0, withClicks, grid)
    }

    /** Plays the clip from the start of [section], clicking its beats when [withClicks]. */
    fun play(section: ClipSection, withClicks: Boolean = false) {
        val grid = beatGridState.now ?: return
        play(grid.beatSeconds.getOrNull(section.startBeat) ?: return, withClicks)
    }

    /** The peaks of the take while it records, or `null` while none records. */
    fun livePeaks() = audio.recorder.livePeaks

    /** Where the playing take stands in seconds, or `null` while it is not playing. */
    fun playheadSeconds() = if (isPlayingState.now) playFromSeconds + audio.clockSeconds - playStartClock else null

    /**
     * Applies what the clip was heard to hold to the music: the key and the tempo and time picked, the sections and
     * arrangement heard in place of the music's own, and a track for each of the chords, melody, bass line and drums
     * heard and added, named from [names], each kept free of the music's own names. Returns whether there was an
     * analysis to apply, telling the user when there was not.
     */
    fun applyHeard(names: HeardTrackNames): Boolean {
        val analysis = state.now.listenClip?.analysis ?: return false.also { messenger.deliver(ListenProblem.noAnalysis) }
        val musicNow = host.musicState.now
        val tempo = analysis.tempoGuesses.getOrNull(tempoPickState.now)
        val music = musicNow.copy(
            key = analysis.keyGuesses.getOrNull(keyPickState.now)?.key ?: musicNow.key,
            bpm = tempo?.bpm?.roundToInt() ?: musicNow.bpm,
            time = tempo?.time ?: musicNow.time,
        )
        val held = host.sheetState.now.tracks.mapTo(mutableSetOf()) { it.name }
        val freeNames = HeardTrackNames(
            chords = freeTrackNameOf(names.chords, held),
            melody = freeTrackNameOf(names.melody, held),
            bass = freeTrackNameOf(names.bass, held),
            drums = freeTrackNameOf(names.drums, held),
        )
        val heard = heardMusicOf(music, analysis, freeNames) ?: return false.also { messenger.deliver(ListenProblem.noAnalysis) }
        host.update(heard.music)
        heard.chordTrack?.takeIf { isChordsAddedState.now }?.let { host.add(it) }
        heard.melodyTrack?.takeIf { isMelodyAddedState.now }?.let { host.add(it) }
        heard.bassTrack?.takeIf { isBassAddedState.now }?.let { host.add(it) }
        heard.drumTrack?.takeIf { isDrumsAddedState.now }?.let { host.add(it) }
        return true
    }

    /**
     * The beats of the tempo guess at [tempoIndex], to click along with the take: the grid the analysis tracked for the
     * likeliest, and for another, its beats laid evenly from the take's first beat. `null` before the take is heard.
     */
    fun clickGridOf(tempoIndex: Int): BeatGrid? {
        val analysis = state.now.listenClip?.analysis ?: return null
        val tracked = analysis.beatGrid ?: return null
        val tempo = analysis.tempoGuesses.getOrNull(tempoIndex)?.takeIf { tempoIndex > 0 } ?: return tracked
        val end = state.now.take?.durationSeconds ?: tracked.beatSeconds.last()
        val beats = generateSequence(tracked.beatSeconds.first()) { it + 60.0 / tempo.bpm }.takeWhile { it < end }.toList()
        return BeatGrid(beats, tempo.time, downbeatPhase = 0)
    }

    /** Removes the clip, its binding to the music and its audio, and records another in its place. */
    fun recordAgain() {
        if (state.now.phase != ListenPhase.Idle) return
        audio.player.stop()
        scope.launch {
            state.now.clipId?.let { clipLibrary.removeClip(it) }
            state.update { it.copy(clipId = null, listenClip = null, take = null) }
            start()
        }
    }

    /**
     * Analyzes the clip for its key, its tempo and time, its beats and sections, and the chords, melody, bass line and
     * drums the user expects of it, in the background, and saves the analysis on it, returning the work under way, or
     * `null` while the listener is busy.
     */
    fun analyze(): Job? {
        if (state.now.phase != ListenPhase.Idle) return null
        return scope.launch {
            state.update { it.copy(phase = ListenPhase.Analyzing) }
            try {
                val listenClip = state.now.listenClip ?: return@launch messenger.deliver(ListenProblem.noClip)
                val wave = readTake() ?: return@launch
                val request = ListenRequest(wave.sampleRate, listenClip.expectedTracks)
                val analysis = worker.run(listenAnalysisTask, request, wave.channels.first()) { progress ->
                    state.update { it.copy(progress = progress) }
                }
                // the clip as it is now, should the user have changed what they expect of it the while, held at once so
                // the analysis reads as done when this ends
                val analyzed = (state.now.listenClip ?: listenClip).copy(analysis = analysis)
                state.update { it.copy(listenClip = analyzed) }
                db.listenClip.saveListenClip(analyzed)
            } catch (problem: BackgroundProblem) {
                messenger.deliver(ListenProblem.analysisFailed(problem.message))
            } finally {
                state.update { it.copy(phase = ListenPhase.Idle, progress = null) }
            }
        }
    }

    /** The user's expectation of a track of the clip, read from its [ExpectedTracks] by [read] and set by [write]. */
    private fun isTrackStateOf(
        read: (ExpectedTracks) -> Boolean,
        write: ExpectedTracks.(Boolean) -> ExpectedTracks,
    ): MutableTap<Boolean> = state.handledTapOf({ read(it.listenClip?.expectedTracks ?: ExpectedTracks()) }) { expects ->
        val listenClip = state.now.listenClip ?: return@handledTapOf
        scope.launch { db.listenClip.saveListenClip(listenClip.copy(expectedTracks = listenClip.expectedTracks.write(expects))) }
    }

    /**
     * Plays the clip from [fromSeconds], clicking each beat of [grid] after it when [withClicks], downbeats louder. The
     * grid is the one its analysis tracked unless another is given.
     */
    fun play(fromSeconds: Double, withClicks: Boolean = false, grid: BeatGrid? = beatGridState.now) {
        tones.stop()
        scope.launch {
            val wave = readTake() ?: return@launch
            val startClock = audio.player.play(listOf(PlacedPcm(wave, 0.0)), fromSeconds)
            playStartClock = startClock
            playFromSeconds = fromSeconds
            val clicks = grid?.takeIf { withClicks } ?: return@launch
            clicks.beatSeconds.forEachIndexed { index, seconds ->
                if (seconds >= fromSeconds) tones.click(startClock + seconds - fromSeconds, clicks.isDownbeat(index))
            }
        }
    }

    private suspend fun start() {
        try {
            audio.recorder.start()
        } catch (error: Throwable) {
            state.update { it.copy(micProblem = error.message ?: "") }
            return messenger.deliver(ClipMicProblem.micFailed(error.message))
        }
        state.update { it.copy(phase = ListenPhase.Recording, micProblem = null) }
    }

    private suspend fun stop() {
        state.update { it.copy(phase = ListenPhase.Saving) }
        try {
            val captured = audio.recorder.stop() ?: return
            val music = host.musicState.now
            val clip = Clip(
                clipId = ClipId.random(),
                name = nextName(music),
                bpm = music.bpm,
                time = music.time,
                soundingKey = music.key,
                bars = 0,
                leadSeconds = 0.0,
                type = ClipType.Listen,
            )
            clipLibrary.saveClip(clip, captured.pcm).toDataOr(messenger) { return }
            db.listenClip.saveListenClip(ListenClip(music.musicId, clip.clipId, Clock.System.now()))
            state.update { it.copy(clipId = clip.clipId, take = captured.pcm) }
            messenger.deliverSuccess("Saved ${clip.name}")
        } finally {
            state.update { it.copy(phase = ListenPhase.Idle) }
        }
    }

    /** The audio of the clip, read once and kept, or `null` after telling the user why there is none. */
    suspend fun readTake(): Wave? {
        state.now.take?.let { return it }
        val clipId = state.now.clipId ?: return null.also { messenger.deliver(ListenProblem.noClip) }
        val take = clipLibrary.readWave(clipId) ?: return null.also { messenger.deliver(ListenProblem.noAudio) }
        state.update { it.copy(take = take) }
        return take
    }

    /** The name of [music] with the first number from 1 that no kept clip holds. */
    private suspend fun nextName(music: Music): String {
        val names = clipLibrary.readClips().mapTo(mutableSetOf()) { it.name }
        return generateSequence(1) { it + 1 }.map { "${music.name} listen $it" }.first { it !in names }
    }
}

/**
 * The [phase] of a [Listener], with its clip [clipId], `null` before one is recorded, bound as [listenClip], and the
 * [progress] of an analysis under way, why the microphone would not start, [micProblem], when it would not, and the
 * audio of the clip, [take], once recorded or read.
 */
data class ListenState(
    val phase: ListenPhase = ListenPhase.Idle,
    val clipId: ClipId? = null,
    val listenClip: ListenClip? = null,
    val progress: ListenProgress? = null,
    val micProblem: String? = null,
    val take: Wave? = null,
)

enum class ListenPhase { Idle, Recording, Saving, Analyzing }

object ListenProblem {
    val noClip = Problem("Record a clip first")
    val noAudio = Problem("The clip's audio could not be read")
    val noAnalysis = Problem("Analyze the clip first")
    fun analysisFailed(message: String?) = Problem("The analysis failed: ${message ?: "no reason given"}")
}
