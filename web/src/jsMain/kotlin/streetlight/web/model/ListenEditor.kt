@file:OptIn(ExperimentalCoroutinesApi::class)

package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.Problem
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.ListenAnalysis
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
 * Listens to the reference clip [clipId] of the music of [host], or records one when `null`: a free take with no
 * lead-in or click, kept in [clipLibrary] and bound in [db] to the music as a [ListenClip]. Its analysis, saved on the
 * [ListenClip], guesses its key, and its tempo and time, which apply to the music. A new recording becomes the clip.
 */
class ListenEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    clipId: ClipId?,
    private val audio: StudioAudio,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val state = storeOf(ListenState(clipId = clipId))
    val phaseState = state.tapOf { it.phase }

    /** Every key weighed by the clip's analysis, most certain first, or none before one. */
    val keyGuessesState = state.tapOf { it.listenClip?.analysis?.keyGuesses.orEmpty() }

    /** Every tempo weighed by the clip's analysis, most certain first, or none before one. */
    val tempoGuessesState = state.tapOf { it.listenClip?.analysis?.tempoGuesses.orEmpty() }

    val isPlayingState = audio.player.isPlayingState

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

    /** Plays the clip, or stops it while it plays. */
    fun togglePlayback() {
        if (isPlayingState.now) return audio.player.stop()
        scope.launch {
            val wave = readWave() ?: return@launch
            audio.player.play(listOf(PlacedPcm(wave, 0.0)), 0.0)
        }
    }

    /** Analyzes the clip for its key, and its tempo and time, and saves the analysis on it. */
    fun analyze() {
        if (state.now.phase != ListenPhase.Idle) return
        scope.launch {
            state.update { it.copy(phase = ListenPhase.Analyzing) }
            try {
                val listenClip = state.now.listenClip ?: return@launch messenger.deliver(ListenProblem.noClip)
                val wave = readWave() ?: return@launch
                val samples = wave.channels.first()
                val notes = noteActivationsOf(samples, wave.sampleRate)
                val keyGuesses = keyGuessesOf(recognizedChromaOf(notes.chromaFrames(), notes.hopSeconds))
                val tempoGuesses = tempoGuessesOf(onsetCurveOf(samples, wave.sampleRate))
                db.listenClip.saveListenClip(listenClip.copy(analysis = ListenAnalysis(keyGuesses, tempoGuesses)))
            } finally {
                state.update { it.copy(phase = ListenPhase.Idle) }
            }
        }
    }

    /** Hands the viewer the clip as its Ogg Opus file. */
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
            state.update { it.copy(clipId = clip.clipId) }
            messenger.deliverSuccess("Saved ${clip.name}")
        } finally {
            state.update { it.copy(phase = ListenPhase.Idle) }
        }
    }

    /** The audio of the clip, or `null` after telling the user why there is none. */
    private suspend fun readWave(): Wave? {
        val clipId = state.now.clipId ?: return null.also { messenger.deliver(ListenProblem.noClip) }
        return clipLibrary.readWave(clipId) ?: null.also { messenger.deliver(ListenProblem.noAudio) }
    }

    /** The name of [music] with the first number from 1 that no kept clip holds. */
    private suspend fun nextName(music: Music): String {
        val names = clipLibrary.readClips().mapTo(mutableSetOf()) { it.name }
        return generateSequence(1) { it + 1 }.map { "${music.name} listen $it" }.first { it !in names }
    }
}

/** The [phase] of a [ListenEditor], with its clip [clipId], `null` before one is recorded, bound as [listenClip]. */
data class ListenState(
    val phase: ListenPhase = ListenPhase.Idle,
    val clipId: ClipId? = null,
    val listenClip: ListenClip? = null,
)

enum class ListenPhase { Idle, Recording, Saving, Analyzing }

object ListenProblem {
    val noClip = Problem("Record a clip first")
    val noAudio = Problem("The clip's audio could not be read")
}
