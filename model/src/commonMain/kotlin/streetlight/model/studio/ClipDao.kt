package streetlight.model.studio

import kotlinx.coroutines.flow.Flow
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.MixId
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId

/** The clips of a [StudioDb], without their audio. */
interface ClipDao {
    fun flowClips(): Flow<List<Clip>>
    fun flowClip(clipId: ClipId): Flow<Clip?>

    /** The clips sung to the notation [notationId] of the track [trackId], or to the whole track when `null`. */
    suspend fun readClipsOf(trackId: TrackId, notationId: NotationId?): List<Clip>

    /** The clips recorded of the mix [mixId]. */
    fun flowClipsOf(mixId: MixId): Flow<List<Clip>>
    suspend fun saveClip(clip: Clip)
    suspend fun removeClip(clipId: ClipId)
}
