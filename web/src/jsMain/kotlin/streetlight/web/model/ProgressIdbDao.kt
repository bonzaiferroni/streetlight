package streetlight.web.model

import streetlight.model.music.NotationId
import streetlight.model.music.Progress
import streetlight.model.music.TrackId
import streetlight.model.studio.ProgressDao
import streetlight.web.idb.IdbTable

/** The [ProgressDao] of a [StudioIdbDb]. */
class ProgressIdbDao internal constructor(
    private val progresses: IdbTable<Progress>,
) : ProgressDao {
    override suspend fun readProgress(trackId: TrackId, notationId: NotationId?) =
        progresses.read(keyOf(trackId, notationId))
    override suspend fun saveProgress(progress: Progress) = progresses.save(progress)
}
