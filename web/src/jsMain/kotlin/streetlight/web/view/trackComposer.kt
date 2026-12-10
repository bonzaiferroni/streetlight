package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import kotlinx.css.Flex
import kotlinx.css.LinearDimension
import streetlight.model.music.NotationId
import streetlight.model.music.SectionId
import streetlight.model.music.TrackType
import streetlight.model.music.nameOf
import streetlight.model.music.ui.Motif
import streetlight.web.model.TrackEditor
import web.dom.document
import web.events.addEventHandler
import web.events.addEventListener
import web.html.HTMLElement
import web.keyboard.KEY_DOWN
import web.keyboard.KeyboardEvent
import web.pointer.LOST_POINTER_CAPTURE
import web.pointer.POINTER_CANCEL
import web.pointer.POINTER_DOWN
import web.pointer.POINTER_MOVE
import web.pointer.POINTER_UP
import web.pointer.PointerEvent
import web.window.window
import kotlin.math.hypot

/**
 * Renders the composer of the track of [model]: the grid of the sections it plays, above the shelf of its motifs.
 *
 * A motif dragged from the shelf onto an empty section it fits plays there. A section's motif dragged onto another
 * moves there, and dragged out of the grid clears its section. Escape cancels a drag.
 */
context(model: TrackEditor)
fun ViewScope.trackComposer() {
    val sections = mutableMapOf<HTMLElement, SectionId>()
    var drag: ComposerDrag? = null
    lateinit var root: HTMLElement
    lateinit var grid: HTMLElement

    /** The section under the point [x], [y], or `null` for none. */
    fun sectionAt(x: Double, y: Double) = sections.entries.firstOrNull { (element, _) -> element.isAt(x, y) }

    fun end(isCommitted: Boolean) {
        val ending = drag ?: return
        drag = null
        ending.removeEscape()
        ending.ghost?.remove()
        ending.source.parentElement?.unmodify(ComposerStyle.Lifted)
        ending.target?.unmodify(ComposerStyle.Fit)
        root.unmodify(ComposerStyle.Dragging)
        if (root.hasPointerCapture(ending.pointerId)) root.releasePointerCapture(ending.pointerId)
        if (!isCommitted || ending.ghost == null) return
        val to = ending.target?.let { sections[it] }
        val from = ending.from
        when {
            to != null && from != null -> model.moveSection(from, to)
            to != null -> model.addSectionNotation(to, ending.notationId)
            from != null && !grid.isAt(ending.x, ending.y) -> model.clearSection(from)
        }
    }

    /** Lifts the motif of the drag as a ghost the width it takes in the grid, grabbed where it was pressed. */
    fun lift(moving: ComposerDrag) {
        val cells = model.cellsState.now
        val total = cells.sumOf { it.measures }.coerceAtLeast(1)
        val gaps = (cells.size - 1).coerceAtLeast(0) * OverviewStyle.SECTION_GAP_PX
        val width = (grid.getBoundingClientRect().width - gaps) * model.measuresOf(moving.notationId) / total
        // a section's motif lifts whole, every part of it, from the line its parts share
        val lifted = if (moving.from != null) moving.source.parentElement as? HTMLElement ?: moving.source else moving.source
        val rect = lifted.getBoundingClientRect()
        val ghost = (lifted.cloneNode(true) as HTMLElement).modify(ComposerStyle.Ghost)
        ghost.style.width = "${width}px"
        document.body.appendChild(ghost)
        moving.ghost = ghost
        moving.grabX = moving.startX - rect.left
        moving.grabY = moving.startY - rect.top
        if (moving.from != null) lifted.modify(ComposerStyle.Lifted)
        root.modify(ComposerStyle.Dragging)
    }

    fun follow(moving: ComposerDrag, x: Double, y: Double) {
        moving.ghost?.style?.transform = "translate(${x - moving.grabX}px, ${y - moving.grabY}px)"
        val over = sectionAt(x, y)
        // a section's motif moves only to an empty section, while a shelf motif also fills the room after another
        val target = over?.takeIf { (_, sectionId) ->
            (moving.from == null || model.cellsState.now.any { it.sectionId == sectionId && it.notationId == null }) &&
                model.isSectionFit(moving.notationId, sectionId)
        }?.key
        if (target != moving.target) {
            moving.target?.unmodify(ComposerStyle.Fit)
            target?.modify(ComposerStyle.Fit)
            moving.target = target
        }
    }

    /** Starts a drag of [notationId] by the pointer pressed in [event] on [source], from the section [from] if any. */
    fun press(event: PointerEvent, notationId: NotationId, from: SectionId?, source: HTMLElement) {
        if (drag != null) return
        event.preventDefault()
        root.setPointerCapture(event.pointerId)
        val removeEscape = window.addEventHandler(KeyboardEvent.KEY_DOWN) { keyEvent ->
            if (keyEvent.key == "Escape") end(isCommitted = false)
        }
        drag = ComposerDrag(
            notationId, from, source, event.pointerId, removeEscape,
            event.clientX.toDouble(), event.clientY.toDouble(),
        )
    }

    root = column(ComposerStyle.Composer) {
        grid = trackGrid(sections, ::press)
        motifShelf(::press)
    }

    root.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        val moving = drag?.takeIf { it.pointerId == event.pointerId } ?: return@addEventListener
        val x = event.clientX.toDouble()
        val y = event.clientY.toDouble()
        if (moving.ghost == null) {
            if (hypot(x - moving.startX, y - moving.startY) < DRAG_THRESHOLD_PX) return@addEventListener
            lift(moving)
        }
        moving.x = x
        moving.y = y
        follow(moving, x, y)
    })
    root.addEventListener(PointerEvent.POINTER_UP, { event ->
        if (drag?.pointerId == event.pointerId) end(isCommitted = true)
    })
    root.addEventListener(PointerEvent.POINTER_CANCEL, { end(isCommitted = false) })
    root.addEventListener(PointerEvent.LOST_POINTER_CAPTURE, { end(isCommitted = false) })
    onDispose { end(isCommitted = false) }
}

/**
 * Renders a cell for each section of the song under its name, holding what the track plays there, a subcell for each
 * part of the section's own arrangement, then the room left, each section kept in [sections] and a pressed motif
 * handed to [onPress] whole. Returns the grid.
 */
context(model: TrackEditor)
private fun ViewScope.trackGrid(sections: MutableMap<HTMLElement, SectionId>, onPress: MotifPress): HTMLElement =
    flowBlock(model.cellsState, OverviewStyle.Cells) { cells ->
        val track = model.trackState.now
        sections.clear()
        cells.forEach { cell ->
            val column = div(modify(OverviewStyle.Section, Css.Flex.of(Flex(cell.measures)))) {
                textBlock(cell.name, modify(TextSmall, InkDimFg, SingleLine))
                val notationId = cell.notationId
                if (notationId == null) {
                    div(modify(OverviewStyle.Cell, OverviewStyle.Rest)) { textBlock(NO_BREAK_SPACE, TextSmall) }
                } else {
                    val measures = model.measuresOf(notationId).takeIf { it > 0 } ?: cell.measures.toDouble()
                    val room = cell.measures - measures
                    val parts = track.arrangements
                        .firstOrNull { it.notationId == notationId && it.sectionId == cell.sectionId }?.notations
                        ?: listOf(notationId)
                    div(OverviewStyle.Line) {
                        div(modify(OverviewStyle.Line, Css.Flex.of(Flex(measures)))) {
                            parts.forEach { partId ->
                                val partMod = modify(OverviewStyle.Cell, ColorBg(track.trackType.pigment), ComposerStyle.Grab,
                                    Css.Flex.of(Flex(model.measuresOf(partId).takeIf { it > 0 } ?: 1.0)))
                                val part = div(partMod) { textBlock(track.nameOf(partId), modify(TextSmall, SingleLine)) }
                                part.addEventListener(PointerEvent.POINTER_DOWN, { onPress(it, notationId, cell.sectionId, part) })
                            }
                        }
                        if (room > 0) {
                            div(modify(OverviewStyle.Cell, OverviewStyle.Rest, Css.Flex.of(Flex(room)))) {
                                textBlock(NO_BREAK_SPACE, TextSmall)
                            }
                        }
                    }
                }
            }
            cell.sectionId?.let { sections[column] = it }
        }
    }

/** Renders the motifs of the track of [model], each as wide as it would be in the grid, a pressed one handed to [onPress]. */
context(model: TrackEditor)
private fun ViewScope.motifShelf(onPress: MotifPress) {
    flowBlock(model.cellsState, AlignSelfCenter) { cells ->
        val total = cells.sumOf { it.measures }
        val gaps = (cells.size - 1).coerceAtLeast(0) * OverviewStyle.SECTION_GAP_PX
        flowBlock(model.motifsState, modify(ComposerStyle.Shelf, VoidBg, Outline, BorderRadius1, Padding(1))) { motifs ->
            val trackType = model.trackState.now.trackType
            motifs.forEach { motif(it, trackType, total, gaps, onPress) }
        }
    }
}

/**
 * Renders [motif] in the color of [trackType], as wide as its share of [total] measures across the width left by
 * [gaps] pixels of gaps between sections, handed to [onPress] when pressed.
 */
private fun ViewScope.motif(motif: Motif, trackType: TrackType, total: Int, gaps: Int, onPress: MotifPress) {
    val width = Width.of(LinearDimension("calc((100cqw - ${gaps}px) * ${motif.measures} / ${total.coerceAtLeast(1)})"))
    val element = div(modify(OverviewStyle.Cell, ColorBg(trackType.pigment), ComposerStyle.Grab, width)) {
        textBlock(motif.name, modify(TextSmall, SingleLine))
    }
    element.addEventListener(PointerEvent.POINTER_DOWN, { onPress(it, motif.notationId, null, element) })
}

/** A press on a motif: the event, the motif's notation, the section it plays in if any, and its element. */
private typealias MotifPress = (PointerEvent, NotationId, SectionId?, HTMLElement) -> Unit

/**
 * A drag under way of [notationId] by the pointer [pointerId], pressed on [source] at [startX], [startY], from the
 * section [from] or the shelf when `null`. It lifts a [ghost] once it moves past the threshold, and holds the section
 * element it would drop on as [target] and the pointer's last point as [x], [y].
 */
private class ComposerDrag(
    val notationId: NotationId,
    val from: SectionId?,
    val source: HTMLElement,
    val pointerId: Int,
    val removeEscape: () -> Unit,
    val startX: Double,
    val startY: Double,
) {
    var ghost: HTMLElement? = null
    var grabX = 0.0
    var grabY = 0.0
    var target: HTMLElement? = null
    var x = startX
    var y = startY
}

/** Whether the point [x], [y] falls within this element. */
private fun HTMLElement.isAt(x: Double, y: Double) = getBoundingClientRect().let { rect ->
    x >= rect.left && x < rect.right && y >= rect.top && y < rect.bottom
}

/** The distance a pressed pointer moves before a drag starts. */
private const val DRAG_THRESHOLD_PX = 4.0

/** A label that keeps the line of an empty cell. */
private const val NO_BREAK_SPACE = " "
