package streetlight.web.model

import kampfire.model.Messenger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import streetlight.model.music.ClipId
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.music.analysis.heardMusicOf
import streetlight.model.music.freeTrackNameOf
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
     * Replaces the music's sections and arrangement with those the clip's analysis heard, and adds a chord track
     * playing the chords heard in each, a melody track singing the melody heard in each, a bass track playing the bass
     * line heard in each, and a drum track playing the grooves heard in each, each when heard.
     */
    fun applyToMusic() {
        scope.launch {
            val clipId = listener.clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val analysis = listener.listenClipState.now?.analysis ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            val clipName = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            val sheet = host.sheetState.now
            val held = sheet.tracks.mapTo(mutableSetOf()) { it.name }
            val names = HeardTrackNames(
                chords = freeTrackNameOf("Chords from $clipName", held),
                melody = freeTrackNameOf("Melody from $clipName", held),
                bass = freeTrackNameOf("Bass from $clipName", held),
                drums = freeTrackNameOf("Drums from $clipName", held),
            )
            val heard = heardMusicOf(sheet.music, analysis, names) ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            host.update(heard.music)
            heard.chordTrack?.let { host.add(it) }
            heard.melodyTrack?.let { host.add(it) }
            heard.bassTrack?.let { host.add(it) }
            heard.drumTrack?.let { host.add(it) }
            messenger.deliverSuccess("Applied $clipName")
        }
    }

    /** Sets the music's key to the one [guess] proposes. */
    fun apply(guess: KeyGuess) = host.update(host.musicState.now.copy(key = guess.key))

    /** Sets the music's tempo and time to those [guess] proposes. */
    fun apply(guess: TempoGuess) = host.update(host.musicState.now.copy(bpm = guess.bpm.roundToInt(), time = guess.time))
}

private const val JSON_TYPE = "application/json"
