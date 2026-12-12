package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.ui.MusicTarget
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
    private val source = sheet.musicSourceOf(MusicTarget())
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

    /**
     * Adds the notation [notationId] to the end of the mix, or each notation an arrangement plays, in order, unless the
     * mix holds it already.
     */
    fun addNotation(notationId: NotationId) {
        if (holdsNotation(notationId)) return
        val notations = sheet.trackOrNullOf(notationId)?.notationsOf(notationId) ?: return
        update { copy(items = items + notations.map { MixNotation(it.notationId) }) }
    }

    /** Whether the mix captures the notation [notationId], or any notation an arrangement plays. */
    fun holdsNotation(notationId: NotationId): Boolean {
        val notations = sheet.trackOrNullOf(notationId)?.notationsOf(notationId) ?: return false
        return notations.any { notation -> mixStore.now.items.any { it.notationId == notation.notationId } }
    }

    /** Captures [items] in their order, each notation once. */
    fun setItems(items: List<MixNotation>) = update { copy(items = items) }

    fun removeItem(notationId: NotationId) = update { copy(items = items.filter { it.notationId != notationId }) }

    fun setKeepsTime(notationId: NotationId, keepsTime: Boolean) = update {
        copy(items = items.map { if (it.notationId == notationId) it.copy(keepsTime = keepsTime) else it })
    }

    fun setGuided(notationId: NotationId, isGuided: Boolean) = update {
        copy(items = items.map { if (it.notationId == notationId) it.copy(isGuided = isGuided) else it })
    }

    private fun update(edit: Mix.() -> Mix) {
        val mix = mixStore.now.edit()
        mixStore.set(mix)
        scope.launch(messenger = messenger) { mixDao.saveMix(mix) }
    }
}
