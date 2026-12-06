package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.MutableTap
import kampfire.model.Problem
import kampfire.model.mutableTapOf
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import streetlight.model.music.ListenClip
import streetlight.model.music.Music
import streetlight.model.music.MusicSheet
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ClipSection
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.music.analysis.heardSheetOf
import kotlin.math.roundToInt
import streetlight.model.music.analysis.ListenProgress
import streetlight.web.utility.BackgroundProblem
import streetlight.web.utility.BackgroundWorker

/**
 * Listens to the take in [waveState], or records one into it: a free take with no lead-in or click. Its analysis,
 * worked out by [worker] off the page's thread and written onto [listenClipState], listens for the tracks the user
 * expects of it, guesses its key, and its tempo and time, and tracks its beats, which [tones] can click along with
 * it. Where the take and its clip are kept is up to the owner of the two states.
 */
class Listener(
    private val scope: CoroutineScope,
    val listenClipState: MutableTap<ListenClip?>,
    val waveState: MutableTap<Wave?>,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val worker: BackgroundWorker,
    private val messenger: Messenger,
) {
    private val state = storeOf(ListenState())
    val phaseState = state.tapOf { it.phase }

    /** The step an analysis under way last ended, with what it has found so far, or `null` while none runs. */
    val progressState = state.tapOf { it.progress }

    /** Why the microphone would not start the last time it was asked, or `null` once it starts. */
    val micProblemState = state.tapOf { it.micProblem }

    // where the playing take began, on the context's clock and on the take
    private var playStartClock = 0.0
    private var playFromSeconds = 0.0

    /** Every key weighed by the clip's analysis, most certain first, or none before one. */
    val keyGuessesState = listenClipState.tapOf { it?.analysis?.keyGuesses.orEmpty() }

    /** Every tempo weighed by the clip's analysis, most certain first, or none before one. */
    val tempoGuessesState = listenClipState.tapOf { it?.analysis?.tempoGuesses.orEmpty() }

    /** The beats of the clip at its likeliest tempo, or `null` before an analysis tracks them. */
    val beatGridState = listenClipState.tapOf { it?.analysis?.beatGrid }

    /** The sections heard on the clip's beats, in order, or none before an analysis hears them. */
    val sectionsState = listenClipState.tapOf { it?.analysis?.sections.orEmpty() }

    /** The chord heard on each of the clip's beats, or none before an analysis hears them. */
    val chordsState = listenClipState.tapOf { it?.analysis?.chords.orEmpty() }

    /** The notes of the clip's leading voice, or none before an analysis hears them. */
    val melodyState = listenClipState.tapOf { it?.analysis?.melody.orEmpty() }

    /** The notes of the clip's bass line, or none before an analysis hears them. */
    val bassState = listenClipState.tapOf { it?.analysis?.bass.orEmpty() }

    /** The groove of the drums in each of the clip's sections, or none before an analysis hears them. */
    val groovesState = listenClipState.tapOf { it?.analysis?.grooves.orEmpty() }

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
     * A sheet of [music] with what the clip was heard to hold: the key and the tempo and time picked, the sections and
     * arrangement heard, and a track for each of the chords, melody, bass line and drums heard and added, named from
     * [names]. `null` before the clip is heard.
     */
    fun heardOf(music: Music, names: HeardTrackNames): MusicSheet? {
        val analysis = listenClipState.now?.analysis ?: return null
        val tempo = analysis.tempoGuesses.getOrNull(tempoPickState.now)
        val picked = music.copy(
            key = analysis.keyGuesses.getOrNull(keyPickState.now)?.key ?: music.key,
            bpm = tempo?.bpm?.roundToInt() ?: music.bpm,
            time = tempo?.time ?: music.time,
        )
        val added = HeardTrackNames(
            chords = names.chords?.takeIf { isChordsAddedState.now },
            melody = names.melody?.takeIf { isMelodyAddedState.now },
            bass = names.bass?.takeIf { isBassAddedState.now },
            drums = names.drums?.takeIf { isDrumsAddedState.now },
        )
        return heardSheetOf(picked, analysis, added)
    }

    /**
     * The beats of the tempo guess at [tempoIndex], to click along with the take: the grid the analysis tracked for the
     * likeliest, and for another, its beats laid evenly from the take's first beat. `null` before the take is heard.
     */
    fun clickGridOf(tempoIndex: Int): BeatGrid? {
        val analysis = listenClipState.now?.analysis ?: return null
        val tracked = analysis.beatGrid ?: return null
        val tempo = analysis.tempoGuesses.getOrNull(tempoIndex)?.takeIf { tempoIndex > 0 } ?: return tracked
        val end = waveState.now?.durationSeconds ?: tracked.beatSeconds.last()
        val beats = generateSequence(tracked.beatSeconds.first()) { it + 60.0 / tempo.bpm }.takeWhile { it < end }.toList()
        return BeatGrid(beats, tempo.time, downbeatPhase = 0)
    }

    /** Clears the take and records another in its place. */
    fun recordAgain() {
        if (state.now.phase != ListenPhase.Idle) return
        audio.player.stop()
        waveState.set(null)
        scope.launch { start() }
    }

    /**
     * Analyzes the clip for its key, its tempo and time, its beats and sections, and the chords, melody, bass line and
     * drums the user expects of it, in the background, and writes the analysis onto it, returning the work under way, or
     * `null` while the listener is busy.
     */
    fun analyze(): Job? {
        if (state.now.phase != ListenPhase.Idle) return null
        return scope.launch {
            state.update { it.copy(phase = ListenPhase.Analyzing) }
            try {
                val listenClip = listenClipState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
                val wave = waveState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
                val request = ListenRequest(wave.sampleRate, listenClip.expectedTracks)
                val analysis = worker.run(listenAnalysisTask, request, wave.channels.first()) { progress ->
                    state.update { it.copy(progress = progress) }
                }
                // onto the clip as it is now, should the user have changed what they expect of it the while
                listenClipState.update { it?.copy(analysis = analysis) }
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
    ): MutableTap<Boolean> = listenClipState.mutableTapOf({ read(it?.expectedTracks ?: ExpectedTracks()) }) { expects ->
        this?.let { it.copy(expectedTracks = it.expectedTracks.write(expects)) }
    }

    /**
     * Plays the clip from [fromSeconds], clicking each beat of [grid] after it when [withClicks], downbeats louder. The
     * grid is the one its analysis tracked unless another is given.
     */
    fun play(fromSeconds: Double, withClicks: Boolean = false, grid: BeatGrid? = beatGridState.now) {
        tones.stop()
        val wave = waveState.now ?: return messenger.deliver(ListenProblem.noClip)
        scope.launch {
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
            audio.recorder.stop()?.let { waveState.set(it.pcm) }
        } finally {
            state.update { it.copy(phase = ListenPhase.Idle) }
        }
    }
}

/**
 * The [phase] of a [Listener], the [progress] of an analysis under way, and why the microphone would not start,
 * [micProblem], when it would not.
 */
data class ListenState(
    val phase: ListenPhase = ListenPhase.Idle,
    val progress: ListenProgress? = null,
    val micProblem: String? = null,
)

enum class ListenPhase { Idle, Recording, Saving, Analyzing }

object ListenProblem {
    val noClip = Problem("Record a clip first")
    val noAudio = Problem("The clip's audio could not be read")
    val noAnalysis = Problem("Analyze the clip first")
    fun analysisFailed(message: String?) = Problem("The analysis failed: ${message ?: "no reason given"}")
}
