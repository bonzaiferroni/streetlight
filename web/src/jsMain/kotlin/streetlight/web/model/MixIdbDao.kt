package streetlight.web.model

import streetlight.model.music.Mix
import streetlight.model.music.MixId
import streetlight.model.studio.MixDao
import streetlight.web.idb.IdbTable

/** The [MixDao] of a [StudioIdbDb]. */
class MixIdbDao internal constructor(
    private val mixes: IdbTable<Mix>,
) : MixDao {
    override fun flowMixes() = mixes.rowsFlow
    override fun flowMix(mixId: MixId) = mixes.flowRow(mixId.toString())
    override suspend fun saveMix(mix: Mix) = mixes.save(mix)
    override suspend fun removeMix(mixId: MixId) = mixes.remove(mixId.toString())
}
