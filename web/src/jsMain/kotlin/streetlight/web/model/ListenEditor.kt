package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.Problem
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.ClipType
import streetlight.model.music.ListenClip
import streetlight.model.music.Music
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.music.analysis.keyGuessesOf
import streetlight.model.music.analysis.noteActivationsOf
import streetlight.model.music.analysis.onsetCurveOf
import streetlight.model.music.analysis.recognizedChromaOf
import streetlight.model.music.analysis.tempoGuessesOf
import streetlight.model.studio.StudioDb
import streetlight.web.utility.downloadFile
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * Records clips of the music of [host] to listen to: free takes with no lead-in or click, kept in [clipLibrary] and
 * bound in [db] to the music as a [ListenClip]. Analyzes the latest for guesses of its key, and of its tempo and
 * time, which apply to the music.
 */
class ListenEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    private val audio: StudioAudio,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val state = storeOf(ListenState())
    val phaseState = state.tapOf { it.phase }

    /** The clip recorded latest, or `null` before the first. */
    val clipIdState = state.tapOf { it.clipId }

    /** Every key weighed by the last analysis, most certain first, or none before one. */
    val keyGuessesState = state.tapOf { it.keyGuesses }

    /** Every tempo weighed by the last analysis, most certain first, or none before one. */
    val tempoGuessesState = state.tapOf { it.tempoGuesses }

    val isPlayingState = audio.player.isPlayingState

    init {
        scope.launch {
            db.listenClip.flowListenClips(host.musicState.now.musicId).collect { clips ->
                state.update { it.copy(clipId = clips.maxByOrNull { clip -> clip.recordedAt }?.clipId) }
            }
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

    /** Plays the latest clip, or stops it while it plays. */
    fun togglePlayback() {
        if (isPlayingState.now) return audio.player.stop()
        scope.launch {
            val wave = readLatestWave() ?: return@launch
            audio.player.play(listOf(PlacedPcm(wave, 0.0)), 0.0)
        }
    }

    /** Reads the key and tempo of the latest clip. */
    fun analyze() {
        if (state.now.phase != ListenPhase.Idle) return
        scope.launch {
            state.update { it.copy(phase = ListenPhase.Analyzing) }
            try {
                val wave = readLatestWave() ?: return@launch
                val samples = wave.channels.first()
                val notes = noteActivationsOf(samples, wave.sampleRate)
                val keyGuesses = keyGuessesOf(recognizedChromaOf(notes.chromaFrames(), notes.hopSeconds))
                val tempoGuesses = tempoGuessesOf(onsetCurveOf(samples, wave.sampleRate))
                state.update { it.copy(keyGuesses = keyGuesses, tempoGuesses = tempoGuesses) }
            } finally {
                state.update { it.copy(phase = ListenPhase.Idle) }
            }
        }
    }

    /** Hands the viewer the latest clip as its Ogg Opus file. */
    fun export() {
        scope.launch {
            val clipId = state.now.clipId ?: return@launch messenger.deliver(ListenProblem.noClip)
            val bytes = clipLibrary.readBytes(clipId) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(bytes, "$name.opus", OGG_TYPE)
        }
    }

    /** Sets the music's key to the one [guess] proposes. */
    fun apply(guess: KeyGuess) = host.update(host.musicState.now.copy(key = guess.key))

    /** Sets the music's tempo and time to those [guess] proposes. */
    fun apply(guess: TempoGuess) = host.update(host.musicState.now.copy(bpm = guess.bpm.roundToInt(), time = guess.time))

    private suspend fun start() {
        try {
            audio.recorder.start()
        } catch (error: Throwable) {
            return messenger.deliver(ClipMicProblem.micFailed(error.message))
        }
        state.update { it.copy(phase = ListenPhase.Recording) }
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
            messenger.deliverSuccess("Saved ${clip.name}")
        } finally {
            state.update { it.copy(phase = ListenPhase.Idle) }
        }
    }

    /** The audio of the latest clip, or `null` after telling the user why there is none. */
    private suspend fun readLatestWave(): Wave? {
        val clipId = state.now.clipId ?: return null.also { messenger.deliver(ListenProblem.noClip) }
        return clipLibrary.readWave(clipId) ?: null.also { messenger.deliver(ListenProblem.noAudio) }
    }

    /** The name of [music] with the first number from 1 that no kept clip holds. */
    private suspend fun nextName(music: Music): String {
        val names = clipLibrary.readClips().mapTo(mutableSetOf()) { it.name }
        return generateSequence(1) { it + 1 }.map { "${music.name} listen $it" }.first { it !in names }
    }
}

/** The [phase] of a [ListenEditor], with the clip [clipId] recorded latest and the guesses of the last analysis. */
data class ListenState(
    val phase: ListenPhase = ListenPhase.Idle,
    val clipId: ClipId? = null,
    val keyGuesses: List<KeyGuess> = emptyList(),
    val tempoGuesses: List<TempoGuess> = emptyList(),
)

enum class ListenPhase { Idle, Recording, Saving, Analyzing }

object ListenProblem {
    val noClip = Problem("Record a clip first")
    val noAudio = Problem("The clip's audio could not be read")
}
