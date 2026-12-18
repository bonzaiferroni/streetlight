package koala.dom

import js.array.asList
import js.array.toJsArray
import js.promise.Promise
import koala.page.Id
import kotlinx.coroutines.isActive
import web.dom.Document
import web.dom.document
import web.dom.ElementId
import web.html.HTMLElement
import web.viewtransition.StartViewTransitionOptions
import web.viewtransition.ViewTransition
import koala.dom.component.closePopover
import koala.dom.component.open
import koala.dom.component.popover

val Id.elementId get() = ElementId(identifier)

/** The element with [id]. Throws when there is none. */
fun Document.getElementById(id: Id) = getElementById(id.elementId) ?: error("Element not found: $id")
fun Document.getElementOrNullById(id: String) = getElementById(ElementId(id))
fun Document.getElementOrNullById(id: Id) = getElementById(id.elementId)

/** A view transition waiting to capture its scope, and the updates it will run. */
private class PendingTransition(val updates: MutableList<() -> Unit>) {
    lateinit var transition: ViewTransition
}

/** The transition waiting to capture a scope and the one under way there, each `null` when there is none. */
private class TransitionSlot {
    var pending: PendingTransition? = null
    var running: ViewTransition? = null
}

/** The slots of the scopes with a transition waiting or under way, the document among them. */
private val slots = mutableMapOf<Any, TransitionSlot>()

/** Whether the browser can scope a view transition to an element. */
private val isScopedSupported: Boolean = js("typeof Element.prototype.startViewTransition === 'function'")

/**
 * Runs [updateCallback] inside a view transition of [types], scoped to [scope] where the browser can, otherwise to the
 * whole document, returning it.
 *
 * A call made while a transition waits to capture its scope joins it with its types and returns it, so changes from
 * one state update animate together. The updates run in the order they were called. A call made while a transition
 * animates runs [updateCallback] at once and returns that transition, which shows the change in its live new state.
 * A transition of the whole document is joined in the same way by every scope.
 *
 * An update held here outlives the view that queued it, so a view calls [ViewScope.viewTransition] instead.
 */
internal fun Document.viewTransition(
    types: Set<String> = emptySet(),
    scope: HTMLElement? = null,
    updateCallback: () -> Unit,
): ViewTransition {
    val target: Any = scope?.takeIf { isScopedSupported } ?: this
    val slot = slots.getOrPut(target) { TransitionSlot() }
    val documentSlot = slots[this]
    for (held in listOfNotNull(documentSlot, slot).distinct()) {
        held.pending?.let {
            it.updates += updateCallback
            types.forEach { type -> it.transition.types.add(type.toJsString()) }
            return it.transition
        }
        // a second transition would skip this one, snapping its flight to the end
        held.running?.let {
            updateCallback()
            return it
        }
    }
    val next = PendingTransition(mutableListOf(updateCallback))
    slot.pending = next
    val options = StartViewTransitionOptions(
        types = types.map { it.toJsString() }.toJsArray(),
        update = {
            slot.pending = null
            // each update runs even when one before it fails, and the first failure is thrown after
            val failures = next.updates.mapNotNull { update -> runCatching(update).exceptionOrNull() }
            failures.firstOrNull()?.let { throw it }
            null
        },
    )
    val transition = when (target) {
        this -> startViewTransition(options)
        else -> target.asDynamic().startViewTransition(options).unsafeCast<ViewTransition>()
    }
    next.transition = transition
    slot.running = transition
    transition.finished.then {
        if (slot.running === transition) slot.running = null
        if (slot.pending == null && slot.running == null) slots.remove(target)
        null
    }
    return transition
}

/**
 * [Document.viewTransition] for an update of this view within [scope], or the whole document when `null`, skipped once
 * the view's content is cleared or disposed.
 */
fun ViewScope.viewTransition(
    scope: HTMLElement?,
    types: Set<String> = emptySet(),
    updateCallback: () -> Unit,
): ViewTransition {
    val content = contentScope
    return document.viewTransition(types, scope) { if (content.isActive) updateCallback() }
}

/** Closes every open popover. */
fun Document.closeOpenPopovers() = querySelectorAll("[popover]:popover-open").asList().forEach { node ->
    node.closePopover()
}

