package koala.dom

import js.array.asList
import js.array.toJsArray
import js.promise.Promise
import koala.page.Id
import kotlinx.coroutines.isActive
import web.dom.Document
import web.dom.document
import web.dom.ElementId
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

/** The view transition waiting to capture the page and the updates it will run, or `null` when none waits. */
private var pending: PendingTransition? = null

private class PendingTransition(val updates: MutableList<() -> Unit>) {
    lateinit var transition: ViewTransition
}

/** The view transition under way, from its start until it is finished, or `null` when none runs. */
private var running: ViewTransition? = null

/**
 * Runs [updateCallback] inside a view transition of [types], returning it.
 *
 * A call made while a transition waits to capture the page joins it with its types and returns it, so
 * changes from one state update animate together. The updates run in the order they were called. A call made while a
 * transition animates runs [updateCallback] at once and returns that transition, which shows the change in its live
 * new state.
 *
 * An update held here outlives the view that queued it, so a view calls [ViewScope.viewTransition] instead.
 */
internal fun Document.viewTransition(
    types: Set<String> = emptySet(),
    updateCallback: () -> Unit,
): ViewTransition {
    pending?.let {
        it.updates += updateCallback
        types.forEach { type -> it.transition.types.add(type.toJsString()) }
        return it.transition
    }
    // a second transition would skip this one, snapping its flight to the end
    running?.let {
        updateCallback()
        return it
    }
    val next = PendingTransition(mutableListOf(updateCallback))
    pending = next
    val transition = startViewTransition(StartViewTransitionOptions(
        types = types.map { it.toJsString() }.toJsArray(),
        update = {
            pending = null
            // each update runs even when one before it fails, and the first failure is thrown after
            val failures = next.updates.mapNotNull { update -> runCatching(update).exceptionOrNull() }
            failures.firstOrNull()?.let { throw it }
            null
        },
    ))
    next.transition = transition
    running = transition
    transition.finished.then {
        if (running === transition) running = null
        null
    }
    return transition
}

/** [Document.viewTransition] for an update of this view, skipped once the view's content is cleared or disposed. */
fun ViewScope.viewTransition(
    types: Set<String> = emptySet(),
    updateCallback: () -> Unit,
): ViewTransition {
    val content = contentScope
    return document.viewTransition(types) { if (content.isActive) updateCallback() }
}

/** Closes every open popover. */
fun Document.closeOpenPopovers() = querySelectorAll("[popover]:popover-open").asList().forEach { node ->
    node.closePopover()
}

