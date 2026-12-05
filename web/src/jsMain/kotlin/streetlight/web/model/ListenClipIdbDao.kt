package streetlight.web.model

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import streetlight.model.music.ClipId
import streetlight.model.music.ListenClip
import streetlight.model.music.MusicId
import streetlight.model.studio.ListenClipDao
import streetlight.web.idb.IdbTable

/** The [ListenClipDao] of a [StudioIdbDb]. */
class ListenClipIdbDao internal constructor(
    private val listenClips: IdbTable<ListenClip>,
) : ListenClipDao {
    override fun flowListenClips(musicId: MusicId) = listenClips.rowsFlow
        .map { rows -> rows.filter { it.musicId == musicId } }
        .distinctUntilChanged()

    override fun flowListenClip(clipId: ClipId) = listenClips.flowRow(clipId.toString())

    override suspend fun saveListenClip(listenClip: ListenClip) = listenClips.save(listenClip)

    override suspend fun removeListenClip(clipId: ClipId) = listenClips.remove(clipId.toString())
}
