package streetlight.web.model

import kampfire.model.Labeled
import kampfire.model.Messenger
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.ClipType
import streetlight.model.music.ListenClip
import streetlight.model.music.MusicId
import streetlight.model.music.Song
import streetlight.model.music.SongId
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.studio.StudioDb
import streetlight.model.music.analysis.ListenProblem
import streetlight.web.utility.BackgroundWorker
import kotlin.time.Clock

/**
 * Walks the user through making a music from a recording of it: its name, then the recording its [listener] makes
 * and hears, kept in [db] and [clipLibrary] only once the music is built.
 */
class MusicWizard(
    private val scope: CoroutineScope,
    audio: StudioAudio,
    tones: TonePlayer,
    worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val song = Song(SongId.random(), "", "")
    private val music = newMusicOf(song)
    private val state = storeOf(MusicWizardState(stage = MusicWizardStage.Name))
    private val waveStore = storeOf<Wave?>(null)
    private val analysisStore = storeOf<ListenAnalysis?>(null)

    val stageState = state.tapOf { it.stage }

    /** The name of the music, or `null` before it is named. */
    val titleState = state.tapOf { it.name }

    /** The name the user gives the music. */
    val nameState = storeOf("")

    /** The artist the user gives the song, blank for none. */
    val artistState = storeOf("")

    /** The recording of the music, made and heard. */
    val listener = Listener(
        scope = scope,
        analysisState = analysisStore,
        waveState = waveStore,
        audio = audio,
        tones = tones,
        worker = worker,
        messenger = messenger,
    )

    /** Whether the song is being recorded or analyzed, while the wizard holds its stage. */
    val isWorkingState = listener.isBusyState

    fun setStage(stage: MusicWizardStage) = state.update { it.copy(stage = stage) }

    /** Analyzes the recording for the tracks the user expects of it, and moves on to the review once it is analyzed. */
    fun analyze() {
        val analysis = listener.analyze() ?: return
        scope.launch {
            analysis.join()
            if (listener.analysisState.now == null) return@launch
            setStage(MusicWizardStage.Review)
        }
    }

    /**
     * Keeps the music, named and holding what its [listener] heard, with its song and the recording, in [db] and
     * [clipLibrary]. Returns the music's id, or `null` before the recording is analyzed.
     */
    suspend fun build(): MusicId? {
        val name = state.now.name ?: return null
        val wave = waveStore.now ?: return null
        val sheet = listener.sheetOf(music.copy(name = name)) ?: return null.also { messenger.deliver(ListenProblem.noAnalysis) }
        val clip = Clip(
            clipId = ClipId.random(),
            label = name,
            bpm = sheet.music.bpm,
            meter = sheet.music.meter,
            soundingKey = sheet.music.key,
            bars = 0,
            leadSeconds = 0.0,
            type = ClipType.Listen,
        )
        clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return null }
        db.song.saveSong(song.copy(title = name, artist = artistState.now.trim()))
        db.music.saveMusicSheet(sheet)
        db.listenClip.saveListenClip(ListenClip(music.musicId, clip.clipId, Clock.System.now(), analysisStore.now))
        return music.musicId
    }

    /** Names the music for [nameState] and moves on to the recording, returning whether a name was given. */
    fun submitName(): Boolean {
        val name = nameState.now.trim().takeIf { it.isNotEmpty() } ?: return false
        state.update { it.copy(stage = MusicWizardStage.Listen, name = name) }
        return true
    }
}

/** The [stage] of a [MusicWizard] and the [name] given its music. */
data class MusicWizardState(
    val stage: MusicWizardStage,
    val name: String? = null,
)

enum class MusicWizardStage : Labeled {
    Name,
    Listen,
    Review;

    override val label get() = name
}
