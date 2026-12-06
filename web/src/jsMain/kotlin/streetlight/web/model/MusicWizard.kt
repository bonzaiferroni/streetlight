package streetlight.web.model

import kampfire.model.Labeled
import kampfire.model.Messenger
import kampfire.model.handledTapOf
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
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.HeardTrackNames
import streetlight.model.studio.StudioDb
import streetlight.web.utility.BackgroundWorker
import kotlin.time.Clock

/**
 * Walks the user through making a music from a take of it: its name, then the take its [listener] records and hears,
 * kept in [db] and [clipLibrary] only once the music is built.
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
    private val listenClipStore = storeOf<ListenClip?>(null)
    private val waveStore = storeOf<Wave?>(null)

    val stageState = state.tapOf { it.stage }

    /** The name of the music, or `null` before it is named. */
    val titleState = state.tapOf { it.name }

    /** The name the user gives the music. */
    val nameState = storeOf("")

    /** The take of the music, recorded and heard. */
    val listener = Listener(
        scope = scope,
        listenClipState = listenClipStore,
        waveState = waveStore.handledTapOf({ it }) { wave ->
            waveStore.set(wave)
            listenClipStore.set(wave?.let { ListenClip(music.musicId, ClipId.random(), Clock.System.now()) })
        },
        audio = audio,
        tones = tones,
        worker = worker,
        messenger = messenger,
    )

    init {
        scope.launch { listener.phaseState.flow.collect { phase -> state.update { it.copy(isWorking = phase != ListenPhase.Idle) } } }
        scope.launch { listener.listenClipState.flow.collect { clip -> state.update { it.copy(expected = clip?.expectedTracks) } } }
    }

    /** Whether the take is being recorded or heard, while the wizard holds its stage. */
    val isWorkingState = state.tapOf { it.isWorking }

    /** Whether the take was heard for the tracks the user expects of it now. */
    val isHeardAsExpectedState = state.tapOf { it.heardExpected != null && it.heardExpected == it.expected }

    fun setStage(stage: MusicWizardStage) = state.update { it.copy(stage = stage) }

    /** Hears the take for the tracks the user expects of it, and moves on to the review once it is heard. */
    fun hear() {
        val expected = listener.listenClipState.now?.expectedTracks
        val hearing = listener.analyze() ?: return
        scope.launch {
            hearing.join()
            if (listener.listenClipState.now?.analysis == null) return@launch
            state.update { it.copy(stage = MusicWizardStage.Review, heardExpected = expected) }
        }
    }

    /**
     * Keeps the music, named and holding what its [listener] heard, with its song and the take, in [db] and
     * [clipLibrary]. Returns the music's id, or `null` before the take is heard.
     */
    suspend fun build(): MusicId? {
        val name = state.now.name ?: return null
        val listenClip = listenClipStore.now ?: return null
        val wave = waveStore.now ?: return null
        val names = HeardTrackNames(chords = "Chords", melody = "Melody", bass = "Bass", drums = "Drums")
        val sheet = listener.heardOf(music.copy(name = name), names) ?: return null.also { messenger.deliver(ListenProblem.noAnalysis) }
        val clip = Clip(
            clipId = listenClip.clipId,
            name = name,
            bpm = sheet.music.bpm,
            time = sheet.music.time,
            soundingKey = sheet.music.key,
            bars = 0,
            leadSeconds = 0.0,
            type = ClipType.Listen,
        )
        clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return null }
        db.song.saveSong(song.copy(title = name))
        db.music.saveMusicSheet(sheet)
        db.listenClip.saveListenClip(listenClip)
        return music.musicId
    }

    /** Names the music for [nameState] and moves on to the take, returning whether a name was given. */
    fun submitName(): Boolean {
        val name = nameState.now.trim().takeIf { it.isNotEmpty() } ?: return false
        state.update { it.copy(stage = MusicWizardStage.Listen, name = name) }
        return true
    }
}

/**
 * The [stage] of a [MusicWizard], the [name] given its music, whether its take [isWorking], the tracks the user
 * [expected] of the take, and those it was last heard for, [heardExpected].
 */
data class MusicWizardState(
    val stage: MusicWizardStage,
    val name: String? = null,
    val isWorking: Boolean = false,
    val expected: ExpectedTracks? = null,
    val heardExpected: ExpectedTracks? = null,
)

enum class MusicWizardStage : Labeled {
    Name,
    Listen,
    Review;

    override val label get() = name
}
