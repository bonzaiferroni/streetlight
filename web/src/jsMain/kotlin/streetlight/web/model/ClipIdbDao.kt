package streetlight.web.model

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.MixId
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import streetlight.model.studio.ClipDao
import streetlight.web.idb.IdbTable

/** The [ClipDao] of a [StudioIdbDb]. */
class ClipIdbDao internal constructor(
    private val clips: IdbTable<Clip>,
) : ClipDao {
    override fun flowClips() = clips.rowsFlow
    override fun flowClip(clipId: ClipId) = clips.flowRow(clipId.toString())
    override suspend fun readClipsOf(trackId: TrackId, notationId: NotationId?) =
        clips.readRows().filter { it.trackId == trackId && it.notationId == notationId }
    override fun flowClipsOf(mixId: MixId) = clips.rowsFlow
        .map { rows -> rows.filter { it.mixId == mixId } }
        .distinctUntilChanged()
    override suspend fun saveClip(clip: Clip) = clips.save(clip)
    override suspend fun removeClip(clipId: ClipId) = clips.remove(clipId.toString())
}
