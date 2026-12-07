package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.Tap
import kampfire.model.handledTapOf
import kampfire.model.storeOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.ClipType
import streetlight.model.music.ListenClip
import streetlight.model.music.Music
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.studio.StudioDb
import streetlight.web.utility.BackgroundWorker
import streetlight.web.utility.downloadFile
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * Edits the reference clip [clipId] of the music of [host], or one yet to record when `null`, through its [listener]:
 * keeps each recording in [clipLibrary], bound in [db] to the music as a [ListenClip], applies the key and tempo its
 * analysis guesses and what it heard to the music, and hands the viewer the clip and its analysis as files.
 */
class ListenEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    clipId: ClipId?,
    audio: StudioAudio,
    tones: TonePlayer,
    worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val clipIdStore = storeOf(clipId)
    private val listenClipStore = storeOf<ListenClip?>(null)
    private val waveStore = storeOf<Wave?>(null)

    /** The clip edited, or `null` before one is recorded. */
    val clipIdState: Tap<ClipId?> = clipIdStore

    val listener = Listener(
        scope = scope,
        analysisState = listenClipStore.handledTapOf({ it?.analysis }) { setAnalysis(it) },
        waveState = waveStore.handledTapOf({ it }) { setWave(it) },
        audio = audio,
        tones = tones,
        worker = worker,
        messenger = messenger,
    )

    init {
        clipId?.let { scope.launch { load(it) } }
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
            val clipId = clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val bytes = clipLibrary.readBytes(clipId) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(bytes, "$name.opus", OGG_TYPE)
        }
    }

    /** Hands the viewer the clip's analysis as a JSON file. */
    fun exportAnalysis() {
        scope.launch {
            val clipId = clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val analysis = listener.analysisState.now ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            val name = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            downloadFile(Json.encodeToString(analysis).encodeToByteArray(), "$name.analysis.json", JSON_TYPE)
        }
    }

    /**
     * Applies what the clip was heard to hold to the music, through its [listener].
     */
    fun applyToMusic() {
        // td: a box for each property and track the apply carries, so the user picks what changes
        scope.launch {
            val clipId = clipIdState.now ?: return@launch messenger.deliver(ListenProblem.noClip)
            val clipName = clipLibrary.readClip(clipId)?.name ?: clipId.toString()
            val sheet = listener.sheetOf(host.musicState.now) ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            host.sheetState.set(sheet)
            messenger.deliverSuccess("Applied $clipName")
        }
    }

    /** Sets the music's key to the one [guess] proposes. */
    fun apply(guess: KeyGuess) = host.update(host.musicState.now.copy(key = guess.key))

    /** Sets the music's tempo and time to those [guess] proposes. */
    fun apply(guess: TempoGuess) = host.update(host.musicState.now.copy(bpm = guess.bpm.roundToInt(), time = guess.time))

    private suspend fun load(clipId: ClipId) {
        val listenClip = db.listenClip.flowListenClip(clipId).first()
        listenClipStore.set(listenClip)
        listenClip?.analysis?.let { listener.expectedTracksState.set(it.heardFor) }
        waveStore.set(clipLibrary.readWave(clipId) ?: return messenger.deliver(ListenProblem.noAudio))
    }

    /** Sets [analysis] onto the clip, saved to the db once the clip is kept. */
    private fun setAnalysis(analysis: ListenAnalysis?) {
        val listenClip = listenClipStore.now?.copy(analysis = analysis) ?: return
        listenClipStore.set(listenClip)
        if (clipIdStore.now == listenClip.clipId) scope.launch { db.listenClip.saveListenClip(listenClip) }
    }

    /** Sets [wave], bound at once to a new clip, kept in place of the last one, which is removed. */
    private fun setWave(wave: Wave?) {
        val last = clipIdStore.now
        val listenClip = wave?.let { ListenClip(host.musicState.now.musicId, ClipId.random(), Clock.System.now()) }
        waveStore.set(wave)
        listenClipStore.set(listenClip)
        clipIdStore.set(null)
        scope.launch {
            last?.let { clipLibrary.removeClip(it) }
            if (wave != null && listenClip != null) save(wave, listenClip.clipId)
        }
    }

    /** Keeps [wave] as the clip [clipId], with its [ListenClip] as it stands once the clip is kept. */
    private suspend fun save(wave: Wave, clipId: ClipId) {
        val music = host.musicState.now
        val clip = Clip(
            clipId = clipId,
            name = nextName(music),
            bpm = music.bpm,
            time = music.time,
            soundingKey = music.key,
            bars = 0,
            leadSeconds = 0.0,
            type = ClipType.Listen,
        )
        clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return }
        val listenClip = listenClipStore.now?.takeIf { it.clipId == clipId } ?: return
        db.listenClip.saveListenClip(listenClip)
        clipIdStore.set(clipId)
        messenger.deliverSuccess("Saved ${clip.name}")
    }

    /** The name of [music] with the first number from 1 that no kept clip holds. */
    private suspend fun nextName(music: Music): String {
        val names = clipLibrary.readClips().mapTo(mutableSetOf()) { it.name }
        return generateSequence(1) { it + 1 }.map { "${music.name} listen $it" }.first { it !in names }
    }
}

private const val JSON_TYPE = "application/json"
