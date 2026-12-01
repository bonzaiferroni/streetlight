@file:OptIn(ExperimentalWasmJsInterop::class)

package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.*
import koala.modifier.*
import kotlinx.coroutines.flow.combine
import kotlinx.css.Visibility
import kotlinx.css.pct
import streetlight.web.model.Timeline
import web.events.addEventListener
import web.html.HTMLElement
import web.pointer.POINTER_DOWN
import web.pointer.POINTER_MOVE
import web.pointer.POINTER_UP
import web.pointer.PointerEvent
import kotlin.math.abs

/**
 * Renders the timeline: the region places the window shown within the whole composition, and the handle, for a
 * timeline with a cursor, places the cursor within it too, in or out of the window. Dragging the region
 * moves the window, dragging its right edge changes the window's length, and pressing or dragging anywhere else moves
 * the cursor.
 */
context(model: Timeline)
fun ViewScope.timeline() {
    lateinit var timelineElement: HTMLElement
    lateinit var regionElement: HTMLElement
    lateinit var edgeElement: HTMLElement
    val cursorSecondsState = model.cursorSecondsState
    // the handle only for a timeline with a cursor
    var handleElement: HTMLElement? = null
    timelineElement = div(modify(StudioStyle.Timeline, VoidBg)) {
        regionElement = div(StudioStyle.WindowRegion) {
            edgeElement = div(StudioStyle.WindowEdge)
        }
        if (cursorSecondsState != null) handleElement = div(StudioStyle.CursorHandle)
    }

    fun readRatio(event: PointerEvent): Double? {
        val rect = timelineElement.getBoundingClientRect()
        if (rect.width == 0.0) return null
        return (event.clientX - rect.left) / rect.width
    }

    // the cursor and the region both read a press within the whole composition
    fun readTotalSeconds(event: PointerEvent) = readRatio(event)?.let { it * model.totalSecondsState.now }
    fun moveCursor(event: PointerEvent) = readTotalSeconds(event)?.let { model.moveCursor(it) }

    // press or drag the timeline and the handle to move the cursor
    listOfNotNull(timelineElement, handleElement).forEach { element ->
        element.addEventListener(PointerEvent.POINTER_DOWN, { event ->
            event.stopPropagation()
            element.setPointerCapture(event.pointerId)
            moveCursor(event)
        })
        element.addEventListener(PointerEvent.POINTER_MOVE, { event ->
            if (element.hasPointerCapture(event.pointerId)) moveCursor(event)
        })
    }

    // drag the region to move the window, keeping the point it was grabbed by under the pointer, or press it to
    // move the cursor
    var grabX = 0
    var grabOffset = 0.0
    var isDragging = false
    regionElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        event.stopPropagation()
        regionElement.setPointerCapture(event.pointerId)
        grabX = event.clientX
        grabOffset = (readTotalSeconds(event) ?: 0.0) - model.windowState.now.startSeconds
        isDragging = false
    })
    regionElement.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        if (!regionElement.hasPointerCapture(event.pointerId)) return@addEventListener
        if (abs(event.clientX - grabX) > DRAG_THRESHOLD_PX) isDragging = true
        if (isDragging) readTotalSeconds(event)?.let { model.moveWindow(it - grabOffset) }
    })
    regionElement.addEventListener(PointerEvent.POINTER_UP, { event ->
        if (!isDragging) moveCursor(event)
    })

    // drag the region's right edge to change the window's length, which the region must not take for a press
    edgeElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        event.stopPropagation()
        edgeElement.setPointerCapture(event.pointerId)
    })
    edgeElement.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        if (!edgeElement.hasPointerCapture(event.pointerId)) return@addEventListener
        readTotalSeconds(event)?.let { model.resizeWindow(it - model.windowState.now.startSeconds) }
    })
    edgeElement.addEventListener(PointerEvent.POINTER_UP, { event -> event.stopPropagation() })

    launchEffect("laneTimeline") {
        combine(model.windowState.flow, model.totalSecondsState.flow) { window, total -> window to total }
            .collect { (window, total) ->
                regionElement.setStyle(Css.Left.of((window.startSeconds / total * 100).pct))
                regionElement.setStyle(Css.Width.of((window.spanSeconds / total * 100).pct))
            }
    }

    // the window can't be resized while the timeline is locked, so its edge hides
    launchEffect("laneTimeline") {
        model.isLockedState.flow.collect { isLocked ->
            edgeElement.setStyle(Css.Visibility.of(if (isLocked) Visibility.hidden else Visibility.visible))
        }
    }

    // place the handle within the whole composition, as the region is, hidden while the timeline is locked
    val secondsState = cursorSecondsState ?: return
    val handle = handleElement ?: return
    launchEffect("laneTimeline") {
        combine(secondsState.flow, model.totalSecondsState.flow) { cursor, total -> cursor / total }
            .collect { ratio -> handle.setStyle(Css.Left.of((ratio * 100).pct)) }
    }
    launchEffect("laneTimeline") {
        model.isLockedState.flow.collect { isLocked ->
            handle.setStyle(Css.Visibility.of(if (isLocked) Visibility.hidden else Visibility.visible))
        }
    }
}

// the distance a press on the window region travels before it becomes a drag
private const val DRAG_THRESHOLD_PX = 3
