package streetlight.web.model

import js.typedarrays.Int8Array
import js.typedarrays.toByteArray
import kampfire.model.Messenger
import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.mutableTapOf
import kampfire.model.storeOf
import kampfire.model.combine
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import streetlight.model.music.Music
import streetlight.model.music.MusicSheet
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ClipSection
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.ListenProblem
import streetlight.model.music.analysis.heardSheetOf
import streetlight.model.music.analysis.listenedFor
import kotlin.math.roundToInt
import streetlight.model.music.analysis.ListenProgress
import streetlight.web.utility.BackgroundProblem
import streetlight.web.utility.BackgroundWorker
import web.blob.arrayBuffer
import web.file.File

/**
 * Listens to the recording in [waveState], or records one into it, with no lead-in or click. Its analysis,
 * worked out by [worker] off the page's thread and written to [analysisState], listens for the tracks the user
 * expects of it, guesses its key, and its tempo and meter, and tracks its beats, which [tones] can click along with
 * it. Where the wave and its analysis are kept is up to the owner of the two states.
 */
class Listener(
    private val scope: CoroutineScope,
    val analysisState: MutableTap<ListenAnalysis?>,
    val waveState: MutableTap<Wave?>,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val worker: BackgroundWorker,
    private val messenger: Messenger,
) {
    private val state = storeOf(ListenState())

    /** The tracks the user expects of the clip, for its analysis to listen for. */
    val expectedTracksState: MutableTap<ExpectedTracks> = storeOf(ExpectedTracks())

    /** Where the listener stands with its microphone and wave. */
    val phaseState: Tap<ListenPhase> = state.combine(waveState, readValue = ::phaseOf)

    /** Whether an analysis of the clip is under way. */
    val isAnalyzingState: Tap<Boolean> = state.tapOf { it.isAnalyzing }

    /** Whether the clip's analysis listened for each track the user expects of it. */
    val isAnalyzedState: Tap<Boolean> = analysisState.combine(expectedTracksState) { analysis, expected ->
        analysis?.listenedFor(expected) == true
    }

    /** Whether the listener is recording or analyzing, and so takes no other work. */
    val isBusyState: Tap<Boolean> = state.tapOf { it.isRecording || it.isAnalyzing }

    /** The step an analysis under way last ended, with what it has found so far, or `null` while none runs. */
    val progressState = state.tapOf { it.progress }

    // where the playing recording began, on the context's clock and on the recording
    private var playStartClock = 0.0
    private var playFromSeconds = 0.0

    /** Every key weighed by the clip's analysis, most certain first, or none before one. */
    val keyGuessesState = analysisState.tapOf { it?.keyGuesses.orEmpty() }

    /** Every tempo weighed by the clip's analysis, most certain first, or none before one. */
    val tempoGuessesState = analysisState.tapOf { it?.tempoGuesses.orEmpty() }

    /** The beats of the clip at its likeliest tempo, or `null` before an analysis tracks them. */
    val beatGridState = analysisState.tapOf { it?.beatGrid }

    /** The sections heard on the clip's beats, in order, or none before an analysis hears them. */
    val sectionsState = analysisState.tapOf { it?.sections.orEmpty() }

    /** The chord heard on each of the clip's beats, or none before an analysis hears them. */
    val chordsState = analysisState.tapOf { it?.chords.orEmpty() }

    /** The notes of the clip's leading voice, or none before an analysis hears them. */
    val melodyState = analysisState.tapOf { it?.melody.orEmpty() }

    /** The notes of the clip's bass line, or none before an analysis hears them. */
    val bassState = analysisState.tapOf { it?.bass.orEmpty() }

    /** The groove of the drums in each of the clip's sections, or none before an analysis hears them. */
    val groovesState = analysisState.tapOf { it?.grooves.orEmpty() }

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

    /** Starts a recording, or stops the one under way and keeps it. */
    fun toggleRecording() {
        when {
            audio.recorder.isRecordingState.now -> scope.launch { stop() }
            !isBusyState.now -> scope.launch { start() }
        }
    }

    /**
     * Plays the clip, clicking each beat of [grid] when [withClicks], downbeats louder, or stops it while it plays. The
     * grid is the one its analysis tracked unless another is given.
     */
    fun togglePlayback(withClicks: Boolean = false, grid: BeatGrid? = beatGridState.now) {
        if (isPlayingState.now) return stopPlayback()
        play(fromSeconds = 0.0, withClicks, grid)
    }

    /** Stops the clip and its clicks. */
    fun stopPlayback() {
        tones.stop()
        audio.player.stop()
    }

    /** Plays the clip from the start of [section], clicking its beats when [withClicks]. */
    fun play(section: ClipSection, withClicks: Boolean = false) {
        val grid = beatGridState.now ?: return
        play(grid.beatSeconds.getOrNull(section.startBeat) ?: return, withClicks)
    }

    /** The peaks of the recording while it records, or `null` while none records. */
    fun livePeaks() = audio.recorder.livePeaks

    /** Where the playing recording stands in seconds, or `null` while it is not playing. */
    fun playheadSeconds() = if (isPlayingState.now) playFromSeconds + audio.clockSeconds - playStartClock else null

    /**
     * A sheet of [music] with what the clip was heard to hold: the key and the tempo and meter picked, the sections and
     * arrangement heard, and a track for each of the chords, melody, bass line and drums the user expects of it. `null`
     * before an analysis.
     */
    fun sheetOf(music: Music): MusicSheet? {
        val analysis = analysisState.now ?: return null
        val tempo = analysis.tempoGuesses.getOrNull(tempoPickState.now)
        val picked = music.copy(
            key = analysis.keyGuesses.getOrNull(keyPickState.now)?.key ?: music.key,
            bpm = tempo?.bpm?.roundToInt() ?: music.bpm,
            meter = tempo?.meter ?: music.meter,
        )
        return heardSheetOf(picked, analysis, expectedTracksState.now)
    }

    /**
     * The beats of the tempo guess at [tempoIndex], to click along with the recording: the grid the analysis tracked
     * for the likeliest, and for another, its beats laid evenly from the recording's first beat. `null` before an
     * analysis.
     */
    fun clickGridOf(tempoIndex: Int): BeatGrid? {
        val analysis = analysisState.now ?: return null
        val tracked = analysis.beatGrid ?: return null
        val tempo = analysis.tempoGuesses.getOrNull(tempoIndex)?.takeIf { tempoIndex > 0 } ?: return tracked
        val end = waveState.now?.durationSeconds ?: tracked.beatSeconds.last()
        val beats = generateSequence(tracked.beatSeconds.first()) { it + 60.0 / tempo.bpm }.takeWhile { it < end }.toList()
        return BeatGrid(beats, tempo.meter, downbeatPhase = 0)
    }

    /**
     * Takes the audio of [file] as the recording, as if just recorded, or delivers [ListenProblem.noAudio] when the
     * browser cannot read it.
     */
    fun importRecording(file: File) {
        if (isBusyState.now) return
        scope.launch {
            val bytes = Int8Array(file.arrayBuffer()).toByteArray()
            val wave = decodeAudio(audio.context, bytes) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            waveState.set(wave)
        }
    }

    /** Clears the recording, for another to be made. */
    fun clearRecording() {
        if (isBusyState.now) return
        audio.player.stop()
        waveState.set(null)
        analysisState.set(null)
    }

    /**
     * Analyzes the clip for its key, its tempo and meter, its beats and sections, and the chords, melody, bass line and
     * drums the user expects of it, in the background, and writes the analysis onto it, returning the work under way, or
     * `null` while the listener is busy.
     */
    fun analyze(): Job? {
        if (isBusyState.now) return null
        return scope.launch {
            state.update { it.copy(isAnalyzing = true) }
            try {
                val wave = waveState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
                val expected = expectedTracksState.now
                val request = ListenRequest(wave.sampleRate, expected)
                val outcome = worker.run(listenAnalysisTask, request, wave.channels.first()) { progress ->
                    state.update { it.copy(progress = progress) }
                }
                val analysis = outcome.toDataOr(messenger) { return@launch }
                analysisState.set(analysis.copy(heardFor = expected))
            } catch (problem: BackgroundProblem) {
                messenger.deliver(ListenProblem.analysisFailed(problem.message))
            } finally {
                state.update { it.copy(isAnalyzing = false, progress = null) }
            }
        }
    }

    /** The user's expectation of a track of the clip, read from [expectedTracksState] by [read] and set by [write]. */
    private fun isTrackStateOf(
        read: (ExpectedTracks) -> Boolean,
        write: ExpectedTracks.(Boolean) -> ExpectedTracks,
    ): MutableTap<Boolean> = expectedTracksState.mutableTapOf(read, writeValue = write)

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
        state.update { it.copy(isRecording = true, micProblem = null) }
    }

    private suspend fun stop() {
        try {
            audio.recorder.stop()?.let { waveState.set(it.pcm) }
        } finally {
            state.update { it.copy(isRecording = false) }
        }
    }
}

/**
 * The state of a [Listener]: whether it [isRecording], until the recording is kept, whether it [isAnalyzing], the
 * [progress] of an analysis, and why the mic would not start, [micProblem].
 */
private data class ListenState(
    val isRecording: Boolean = false,
    val isAnalyzing: Boolean = false,
    val progress: ListenProgress? = null,
    val micProblem: String? = null,
)

/** Where a [Listener] stands with its microphone: blocked from it, recording, or holding a wave. */
enum class ListenPhase { Idle, Blocked, Recording, Recorded }

/** The [ListenPhase] of a listener at [state], holding [wave]. */
private fun phaseOf(state: ListenState, wave: Wave?) = when {
    state.isRecording -> ListenPhase.Recording
    wave != null -> ListenPhase.Recorded
    state.micProblem != null -> ListenPhase.Blocked
    else -> ListenPhase.Idle
}
