package streetlight.web.model

import kampfire.model.Messenger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import streetlight.model.music.ClipId
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.studio.StudioDb
import streetlight.web.utility.BackgroundWorker
import streetlight.web.utility.downloadFile
import kotlin.math.roundToInt

/**
 * Edits the reference clip [clipId] of the music of [host], or one yet to record when `null`, through its [listener]:
 * applies the key and tempo its analysis guesses and what it heard to the music, and hands the viewer the clip and its
 * analysis as files, read from [clipLibrary].
 */
class ListenEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    clipId: ClipId?,
    audio: StudioAudio,
    tones: TonePlayer,
    worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    db: StudioDb,
    private val messenger: Messenger,
) {
    val listener = Listener(scope, host, clipId, audio, tones, worker, clipLibrary, db, messenger)

    init {
        scope.launch {
            listener.keyPickState.flow.drop(1).collect { pick ->
                listener.keyGuessesState.now.getOrNull(pick)?.let { apply(it) }
            }
        }
        scope.launch {
            listener.tempoPickState.flow.drop(1).collect { pick ->
                listener.tempoGuessesState.now.getOrNull(pick)?.let { apply(it) }
            }
        }
    }

    /** Hands the viewer the clip as its Ogg Opus file. */
    fun export() {
        scope.launch {
            val clipId = listener.clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val bytes = clipLibrary.readBytes(clipId) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(bytes, "$name.opus", OGG_TYPE)
        }
    }

    /** Hands the viewer the clip's analysis as a JSON file. */
    fun exportAnalysis() {
        scope.launch {
            val clipId = listener.clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val analysis = listener.listenClipState.now?.analysis ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(Json.encodeToString(analysis).encodeToByteArray(), "$name.analysis.json", JSON_TYPE)
        }
    }

    /**
     * Applies what the clip was heard to hold to the music, through its [listener], its tracks named for the clip.
     */
    fun applyToMusic() {
        // td: a box for each property and track the apply carries, so the user picks what changes
        scope.launch {
            val clipId = listener.clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val clipName = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            val names = HeardTrackNames(
                chords = "Chords from $clipName",
                melody = "Melody from $clipName",
                bass = "Bass from $clipName",
                drums = "Drums from $clipName",
            )
            if (listener.applyHeard(names)) messenger.deliverSuccess("Applied $clipName")
        }
    }

    /** Sets the music's key to the one [guess] proposes. */
    fun apply(guess: KeyGuess) = host.update(host.musicState.now.copy(key = guess.key))

    /** Sets the music's tempo and time to those [guess] proposes. */
    fun apply(guess: TempoGuess) = host.update(host.musicState.now.copy(bpm = guess.bpm.roundToInt(), time = guess.time))
}

private const val JSON_TYPE = "application/json"
