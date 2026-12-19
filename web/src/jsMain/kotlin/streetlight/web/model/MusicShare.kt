package streetlight.web.model

import kampfire.api.Username
import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.combine
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import streetlight.model.io.ApiClient
import streetlight.model.music.MusicShareContent
import streetlight.model.music.MusicSheet
import streetlight.model.music.ShareStatus
import streetlight.model.music.Song
import streetlight.model.studio.StudioDb

/** Shares the music of [host] as the star [username]'s, and tells how what is shared stands against it. */
class MusicShare(
    scope: CoroutineScope,
    private val host: MusicHost,
    private val username: Username,
    private val db: StudioDb,
    private val api: ApiClient,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val state = storeOf(MusicShareState())

    /** How the shared music stands, or `null` before it is read. */
    val stageState = host.sheetState.combine(state) { sheet, state -> stageOf(sheet, state) }

    /** Whether the song lacks the artist that sharing needs. */
    val isArtistMissingState = state.tapOf { it.isArtistMissing }

    /** The artist the user gives a song that lacks one. */
    val artistState = storeOf("")

    init {
        this.scope.launch(messenger = messenger) {
            val music = host.musicState.now
            val song = db.song.flowSong(music.songId).first()
            val remote = api.music.readShare(music.musicId).toDataOr(messenger) { return@launch }
            state.set { copy(isRead = true, remote = remote, isArtistMissing = song?.artist.isNullOrBlank()) }
        }
    }

    /** Shares the music as it is now, in place of what is shared of it. */
    fun share() = send(ShareStatus.Public, "Shared")

    /** Takes back the notation, leaving the server the music's details. */
    fun stopSharing() = send(ShareStatus.Private, "No longer shared")

    private fun send(shareStatus: ShareStatus, okMessage: String) = scope.launch(messenger = messenger) {
        val sheet = host.sheetState.now
        val held = db.song.flowSong(sheet.music.songId).first() ?: error("song not found")
        val song = if (held.artist.isBlank()) held.copy(artist = artistState.now.trim()) else held
        if (song.artist.isBlank()) {
            messenger.deliver("Who is the song by? \"Traditional\" will do for an unknown artist.")
            return@launch
        }
        val content = MusicShareContent(song, sheet.music, sheet.tracks, shareStatus)
        val remote = api.music.share(content).toDataOr(messenger, okMessage) { return@launch }
        takeSong(remote.song)
        state.set { copy(remote = remote, isArtistMissing = false) }
    }

    /** Makes [song], as the server holds it, the song of the music and of each other music of the one it replaces. */
    private suspend fun takeSong(song: Song) = withContext(NonCancellable) {
        val music = host.musicState.now
        // the open music goes first, so a save of it does not bring back the song it leaves
        host.update(music.copy(songId = song.songId))
        db.music.moveMusics(music.songId, song)
    }

    private fun stageOf(sheet: MusicSheet, state: MusicShareState): MusicShareStage? {
        val remote = state.remote
        return when {
            !state.isRead -> null
            remote == null -> MusicShareStage.Unshared
            remote.username != username -> MusicShareStage.NotOwned
            remote.shareStatus == ShareStatus.Private -> MusicShareStage.Unshared
            remote.music == sheet.music && remote.tracks.toSet() == sheet.tracks.toSet() -> MusicShareStage.Current
            else -> MusicShareStage.Changed
        }
    }
}

/** What the server holds of a music, [remote], once it [isRead], and whether the song [isArtistMissing]. */
data class MusicShareState(
    val isRead: Boolean = false,
    val remote: MusicShareContent? = null,
    val isArtistMissing: Boolean = false,
)

/** How a shared music stands against the one on the device. */
enum class MusicShareStage {
    /** Its notation is not shared. */
    Unshared,

    /** It has changed since it was shared. */
    Changed,

    /** It is as it was shared. */
    Current,

    /** It is another star's. */
    NotOwned,
}
