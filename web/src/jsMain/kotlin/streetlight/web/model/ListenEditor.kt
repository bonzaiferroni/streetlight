package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.handledTapOf
import kampfire.model.storeOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import streetlight.model.music.Clip
import streetlight.model.music.ClipType
import streetlight.model.music.ListenClip
import streetlight.model.music.Music
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.studio.StudioDb
import streetlight.model.music.analysis.ListenProblem
import streetlight.web.utility.BackgroundWorker
import streetlight.web.utility.downloadFile
import kotlin.math.roundToInt
import kotlin.time.Clock

/**
 * Edits the reference clip [initialClip] of the music of [host], holding [initialWave], or none yet recorded when
 * `null`, through its [listener]: keeps the recording in [clipLibrary] and the clip in [db] once it is analyzed,
 * applies the key and tempo its analysis guesses and what it heard to the music, and hands the viewer the clip and its
 * analysis as files.
 */
class ListenEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    initialClip: ListenClip,
    initialWave: Wave?,
    audio: StudioAudio,
    tones: TonePlayer,
    worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val listenClipStore = storeOf(initialClip)
    private val waveStore = storeOf(initialWave)

    val listener = Listener(
        scope = scope,
        analysisState = listenClipStore.handledTapOf({ it.analysis }) { setAnalysis(it) },
        waveState = waveStore.handledTapOf({ it }) { setWave(it) },
        audio = audio,
        tones = tones,
        worker = worker,
        messenger = messenger,
    )

    init {
        initialClip.analysis?.let { listener.expectedTracksState.set(it.heardFor) }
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
    fun exportAudio() {
        scope.launch {
            val clipId = listenClipStore.now.clipId
            val bytes = clipLibrary.readBytes(clipId) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            val name = clipLibrary.readClip(clipId)?.label ?: clipId.toString()
            downloadFile(bytes, "$name.opus", OGG_TYPE)
        }
    }

    /** Hands the viewer the clip's analysis as a JSON file. */
    fun exportAnalysis() {
        scope.launch {
            val clipId = listenClipStore.now.clipId
            val analysis = listener.analysisState.now ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            val name = clipLibrary.readClip(clipId)?.label ?: clipId.toString()
            downloadFile(Json.encodeToString(analysis).encodeToByteArray(), "$name.analysis.json", JSON_TYPE)
        }
    }

    /**
     * Applies what the clip was heard to hold to the music, through its [listener].
     */
    fun applyToMusic() {
        // td: a box for each property and track the apply carries, so the user picks what changes
        scope.launch {
            val clipId = listenClipStore.now.clipId
            val clipName = clipLibrary.readClip(clipId)?.label ?: clipId.toString()
            val sheet = listener.sheetOf(host.musicState.now) ?: return@launch messenger.deliver(ListenProblem.noAnalysis)
            host.sheetState.set(sheet)
            messenger.deliverSuccess("Applied $clipName")
        }
    }

    /** Sets the music's key to the one [guess] proposes. */
    fun apply(guess: KeyGuess) = host.update(host.musicState.now.copy(key = guess.key))

    /** Sets the music's tempo and meter to those [guess] proposes. */
    fun apply(guess: TempoGuess) = host.update(host.musicState.now.copy(bpm = guess.bpm.roundToInt(), meter = guess.meter))

    /** Sets [analysis] onto the clip, kept with its recording once there is one. */
    private fun setAnalysis(analysis: ListenAnalysis?) {
        val listenClip = listenClipStore.now.copy(analysis = analysis)
        listenClipStore.set(listenClip)
        val wave = waveStore.now
        if (analysis != null && wave != null) scope.launch { save(listenClip, wave) }
    }

    /** Sets [wave], recorded now, or clears it and removes what was kept of the last one when `null`. */
    private fun setWave(wave: Wave?) {
        waveStore.set(wave)
        val listenClip = listenClipStore.now
        if (wave != null) listenClipStore.set(listenClip.copy(recordedAt = Clock.System.now()))
        else scope.launch { clipLibrary.removeClip(listenClip.clipId) }
    }

    /** Keeps [listenClip] in the db, with [wave] in [clipLibrary] when it is not kept yet. */
    private suspend fun save(listenClip: ListenClip, wave: Wave) {
        val isKept = clipLibrary.readClip(listenClip.clipId) != null || keep(listenClip, wave)
        if (isKept) db.listenClip.saveListenClip(listenClip)
    }

    /** Keeps [wave] in [clipLibrary] as the clip of [listenClip], returning whether it was kept. */
    private suspend fun keep(listenClip: ListenClip, wave: Wave): Boolean {
        val music = host.musicState.now
        val clip = Clip(
            clipId = listenClip.clipId,
            label = nextName(music),
            bpm = music.bpm,
            meter = music.meter,
            soundingKey = music.key,
            bars = 0,
            leadSeconds = 0.0,
            type = ClipType.Listen,
        )
        clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return false }
        messenger.deliverSuccess("Saved ${clip.label}")
        return true
    }

    /** The name of [music] with the first number from 1 that no kept clip holds. */
    private suspend fun nextName(music: Music): String {
        val names = clipLibrary.readClips().mapNotNullTo(mutableSetOf()) { it.label }
        return generateSequence(1) { it + 1 }.map { "${music.name} listen $it" }.first { it !in names }
    }
}

private const val JSON_TYPE = "application/json"
