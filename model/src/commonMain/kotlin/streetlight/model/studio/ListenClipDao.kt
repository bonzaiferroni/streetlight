package streetlight.model.studio

import kotlinx.coroutines.flow.Flow
import streetlight.model.music.ClipId
import streetlight.model.music.ListenClip
import streetlight.model.music.MusicId

/** The clips bound to musics as references to listen to in a [StudioDb]. */
interface ListenClipDao {
    fun flowListenClips(musicId: MusicId): Flow<List<ListenClip>>
    fun flowListenClip(clipId: ClipId): Flow<ListenClip?>
    suspend fun saveListenClip(listenClip: ListenClip)
    suspend fun removeListenClip(clipId: ClipId)
}
