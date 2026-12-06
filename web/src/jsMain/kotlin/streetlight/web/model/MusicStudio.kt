package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.Ok
import kampfire.model.Outcome
import kampfire.model.ModelScope
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Mix
import streetlight.model.music.MixId
import streetlight.model.music.Mode
import streetlight.model.music.Music
import streetlight.model.music.MusicId
import streetlight.model.music.MusicSheet
import streetlight.model.music.MusicStudy
import streetlight.model.music.Song
import streetlight.model.music.SongId
import streetlight.model.music.SongMusic
import streetlight.model.music.TimeSignature
import streetlight.model.music.text.SongMarkdown
import streetlight.model.studio.StudioDb
import streetlight.model.ui.MusicClipRoute
import streetlight.model.ui.MusicEditorRoute
import streetlight.model.ui.MusicMixRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.model.ui.MusicStudioRoute
import streetlight.model.ui.MusicStudyRoute
import streetlight.model.ui.MusicWizardRoute

/**
 * The musics kept in [db], each with its song, their studies and mixes, and the record in focus with what it opens.
 * Problems go to [messenger].
 */
class MusicStudio(
    scope: CoroutineScope,
    initialRoute: MusicStudioRoute,
    private val db: StudioDb,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val state = storeOf(MusicStudioState())

    val songsState = state.tapOf { it.songs }
    val focusState = state.tapOf { it.focus }
    val studiesState = state.tapOf { it.studies }
    val mixesState = state.tapOf { it.mixes }

    init {
        setFocus(initialRoute)
        scope.launch {
            db.music.flowSongMusics().collect { songs ->
                state.set { copy(songs = songs) }
            }
        }
        scope.launch {
            db.study.flowMusicStudies().collect { studies ->
                state.set { copy(studies = studies) }
            }
        }
        scope.launch {
            db.mix.flowMixes().collect { mixes ->
                state.set { copy(mixes = mixes) }
            }
        }
    }

    fun setFocus(route: MusicStudioRoute) {
        scope.cancelAndLaunch("setFocus") {
            val focus = when (route) {
                MusicStudioIndexRoute -> null
                is MusicEditorRoute -> db.music.readMusicSheet(route.musicId)?.let { sheet ->
                    MusicStudioFocus.Music(sheet, db.study.flowStudies(route.musicId).first())
                }
                is MusicStudyRoute -> db.study.flowMusicStudies().first()
                    .firstOrNull { it.study.trackId == route.trackId && it.study.notationId == route.notationId }
                    ?.let { MusicStudioFocus.Study(it, db.clip.readClipsOf(route.trackId, route.notationId)) }
                is MusicClipRoute -> readClipFocus(route)
                is MusicMixRoute -> db.mix.flowMix(route.mixId).first()?.let { mix ->
                    db.music.readMusicSheet(mix.musicId)?.let { MusicStudioFocus.Mix(mix, it) }
                }
                is MusicWizardRoute -> MusicStudioFocus.Wizard(route.musicId?.let { db.music.readMusicSheet(it) })
            }
            state.set { copy(focus = focus) }
        }
    }

    /** The focus of the clip [route] names with the sheet of its track's music, or `null` when either is gone. */
    private suspend fun readClipFocus(route: MusicClipRoute): MusicStudioFocus.Clip? {
        val clip = db.clip.flowClip(route.clipId).first() ?: return null
        val trackId = clip.trackId ?: return null
        val track = db.track.flowTrack(trackId).first() ?: return null
        val sheet = db.music.readMusicSheet(track.musicId) ?: return null
        return MusicStudioFocus.Clip(clip, sheet)
    }

    /** Stores a new song titled [title] with a music of the same name, returning the music's id. */
    suspend fun create(title: String) = db.createSongMusic(title).musicId

    /**
     * Stores a new song and its music read from the markdown [text], titled for [fileName] when it names no title,
     * returning the music's id, or gives the problem that kept it from being read.
     */
    suspend fun importSong(text: String, fileName: String): Outcome<MusicId> {
        val song = Song(SongId.random(), fileName.substringBeforeLast('.'), "")
        val read = SongMarkdown.read(text, song, newMusicOf(song)).toDataOr { return it }

        db.song.saveSong(read.song)
        db.music.saveMusicSheet(read.sheet)
        return Ok(read.sheet.music.musicId)
    }

    /** Stores a new, empty mix of [music] named for it, returning its id. */
    suspend fun createMix(music: Music): MixId {
        val mix = Mix(MixId.random(), music.musicId, "${music.name} Mix")
        db.mix.saveMix(mix)
        return mix.mixId
    }

    fun removeMix(mixId: MixId) {
        scope.launch { db.mix.removeMix(mixId) }
    }

    /** Removes the music of [songMusic], and its song when the song has no other music. Clips stay in the library. */
    fun remove(songMusic: SongMusic) {
        val songId = songMusic.song.songId
        val musicId = songMusic.music.musicId
        scope.launch {
            val musics = db.music.flowMusics(songId).first()
            if (musics.all { it.musicId == musicId }) db.song.removeSong(songId)
            else db.music.removeMusic(musicId)
        }
    }

    /** Downloads [sheet] as markdown under its song's title and artist, written in the notation style. */
    suspend fun exportMarkdown(sheet: MusicSheet) {
        val song = db.song.flowSong(sheet.music.songId).first() ?: return
        exportMarkdown(song, sheet)
    }
}

data class MusicStudioState(
    val focus: MusicStudioFocus? = null,
    val songs: List<SongMusic> = emptyList(),
    val studies: List<MusicStudy> = emptyList(),
    val mixes: List<Mix> = emptyList(),
)

sealed interface MusicStudioFocus {
    data class Music(val sheet: MusicSheet, val studies: List<streetlight.model.music.Study>) : MusicStudioFocus
    data class Study(val musicStudy: MusicStudy, val clips: List<streetlight.model.music.Clip>) : MusicStudioFocus
    data class Clip(val clip: streetlight.model.music.Clip, val sheet: MusicSheet) : MusicStudioFocus
    data class Mix(val mix: streetlight.model.music.Mix, val sheet: MusicSheet) : MusicStudioFocus

    /** The wizard, on the music of [sheet] once it is named, `null` before. */
    data class Wizard(val sheet: MusicSheet?) : MusicStudioFocus
}

/** Stores a new song titled [title] with a music of the same name, in C major and 4/4, returning the music. */
suspend fun StudioDb.createSongMusic(title: String): Music {
    val created = Song(SongId.random(), title, "")
    val music = newMusicOf(created)
    song.saveSong(created)
    this.music.saveMusic(music)
    return music
}

/** A music of [song] named for its title, in C major and 4/4. */
internal fun newMusicOf(song: Song) = Music(
    musicId = MusicId.random(),
    songId = song.songId,
    name = song.title,
    key = Key(Chroma.of(0), Mode.Major),
    time = TimeSignature(4, 4),
)
