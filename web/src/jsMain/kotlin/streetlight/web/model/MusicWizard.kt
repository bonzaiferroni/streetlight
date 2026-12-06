package streetlight.web.model

import kampfire.model.Labeled
import kampfire.model.Messenger
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import streetlight.model.music.MusicId
import streetlight.model.music.MusicSheet
import streetlight.model.studio.StudioDb
import streetlight.web.utility.BackgroundWorker

/**
 * Walks the user through making a music from a take of it, on the music of [initialSheet], or one yet to name when
 * `null`: its name, kept in [db], then the take its [listener] records and hears.
 */
class MusicWizard(
    private val scope: CoroutineScope,
    initialSheet: MusicSheet?,
    private val audio: StudioAudio,
    private val tones: TonePlayer,
    private val worker: BackgroundWorker,
    private val clipLibrary: ClipLibrary,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val state = storeOf(MusicWizardState(
        stage = if (initialSheet == null) MusicWizardStage.Name else MusicWizardStage.Listen,
        sheet = initialSheet,
    ))

    val stageState = state.tapOf { it.stage }

    /** The name of the music, or `null` before it is named. */
    val titleState = state.tapOf { it.sheet?.music?.name }

    /** The name the user gives the music. */
    val nameState = storeOf(initialSheet?.music?.name ?: "")

    /** The music being made, read once it is named. */
    val host by lazy {
        MusicHost(scope, state.now.sheet ?: error("The wizard's music is not yet named"), emptyList(), db)
    }

    /** The take of the music, recorded and heard. */
    val listener by lazy { Listener(scope, host, null, audio, tones, worker, clipLibrary, db, messenger) }

    fun setStage(stage: MusicWizardStage) = state.update { it.copy(stage = stage) }

    /**
     * Names the music for [nameState], creating it with its song the first time, and moves on to the take, returning
     * the music's id, or `null` while the name is blank.
     */
    suspend fun submitName(): MusicId? {
        val name = nameState.now.trim().takeIf { it.isNotEmpty() } ?: return null
        val sheet = state.now.sheet?.let { rename(it, name) }
            ?: db.music.readMusicSheet(db.createSongMusic(name).musicId)
            ?: return null
        state.update { it.copy(stage = MusicWizardStage.Listen, sheet = sheet) }
        return sheet.music.musicId
    }

    /** [sheet] with its music, and the song it plays, renamed [name]. */
    private suspend fun rename(sheet: MusicSheet, name: String): MusicSheet {
        val music = sheet.music.copy(name = name)
        host.update(music)
        db.song.flowSong(music.songId).first()?.let { db.song.saveSong(it.copy(title = name)) }
        return sheet.copy(music = music)
    }
}

/** The [stage] of a [MusicWizard], on the music of [sheet] once it is named. */
data class MusicWizardState(
    val stage: MusicWizardStage,
    val sheet: MusicSheet?,
)

enum class MusicWizardStage : Labeled {
    Name,
    Listen,
    Review;

    override val label get() = name
}
