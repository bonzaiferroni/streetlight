package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.Mix
import streetlight.model.music.MixNotation
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.notationsOf
import streetlight.model.music.trackOrNullOf
import streetlight.model.music.ui.mixTableOf
import streetlight.model.music.ui.mixTimelineOf
import streetlight.model.music.ui.musicSourceOf
import streetlight.model.studio.MixDao

/** The editor of the mix [initialMix] over [sheet], storing each edit in [mixDao] at once. Problems go to [messenger]. */
class MixEditor(
    scope: CoroutineScope,
    initialMix: Mix,
    val sheet: MusicSheet,
    private val mixDao: MixDao,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val mixStore = storeOf(initialMix)
    private val source = sheet.musicSourceOf(null, null)
    val mixState: Tap<Mix> = mixStore
    val itemsState = mixStore.tapOf { it.items }
    /** The overview of the mix's session, its captures then its performance. */
    val tableState = mixStore.tapOf { sheet.mixTableOf(source.mixTimelineOf(it, 0)) }

    init {
        // a session binds the mix to its latest take, so the next edit keeps the binding
        this.scope.launch {
            mixDao.flowMix(initialMix.mixId).collect { stored ->
                val clipId = stored?.clipId ?: return@collect
                if (clipId != mixStore.now.clipId) mixStore.set(mixStore.now.copy(clipId = clipId))
            }
        }
    }

    /** Adds the notation [notationId] to the end of the mix, or each notation an arrangement plays, in order. */
    fun addNotation(notationId: NotationId) {
        val notations = sheet.trackOrNullOf(notationId)?.notationsOf(notationId) ?: return
        update { copy(items = items + notations.map { MixNotation(it.notationId) }) }
    }

    fun removeItem(index: Int) = update { copy(items = items.filterIndexed { i, _ -> i != index }) }

    /** Moves the item at [index] [offset] places, held within the mix. */
    fun moveItem(index: Int, offset: Int) = update {
        val target = (index + offset).coerceIn(items.indices)
        copy(items = items.toMutableList().apply { add(target, removeAt(index)) })
    }

    fun setGuided(index: Int, isGuided: Boolean) = update {
        copy(items = items.mapIndexed { i, item -> if (i == index) item.copy(isGuided = isGuided) else item })
    }

    private fun update(edit: Mix.() -> Mix) {
        val mix = mixStore.now.edit()
        mixStore.set(mix)
        scope.launch(messenger = messenger) { mixDao.saveMix(mix) }
    }
}
