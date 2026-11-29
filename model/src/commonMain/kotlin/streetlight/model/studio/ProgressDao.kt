package streetlight.model.studio

import streetlight.model.music.NotationId
import streetlight.model.music.Progress
import streetlight.model.music.TrackId

/** The progress of each study of a [StudioDb]. */
interface ProgressDao {
    /** The progress on the notation [notationId] of the track [trackId], or the whole track when `null`. */
    suspend fun readProgress(trackId: TrackId, notationId: NotationId?): Progress?

    /** Stores [progress] in place of any of its track or notation. */
    suspend fun saveProgress(progress: Progress)
}
