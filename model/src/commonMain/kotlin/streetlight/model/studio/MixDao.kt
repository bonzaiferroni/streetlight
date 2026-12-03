package streetlight.model.studio

import kotlinx.coroutines.flow.Flow
import streetlight.model.music.Mix
import streetlight.model.music.MixId

/** The mixes of a [StudioDb]. */
interface MixDao {
    fun flowMixes(): Flow<List<Mix>>
    fun flowMix(mixId: MixId): Flow<Mix?>
    suspend fun saveMix(mix: Mix)
    suspend fun removeMix(mixId: MixId)
}
