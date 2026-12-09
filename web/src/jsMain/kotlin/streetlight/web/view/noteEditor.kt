package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.reactIn
import kampfire.model.storeOf
import kampfire.model.tapOf
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.flowText
import koala.dom.layout.flowBlock
import koala.external.resizeFlow
import koala.modifier.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.html.js.canvas
import streetlight.model.music.Beats
import streetlight.model.music.Phrase
import streetlight.model.music.restAfterOf
import streetlight.model.music.restBeforeOf
import streetlight.model.music.shiftNote
import streetlight.model.music.TrackType
import streetlight.model.music.resizeNote
import streetlight.model.music.text.noteStatusText
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteEditor
import streetlight.web.model.TimeWindow
import streetlight.web.model.Timeline
import streetlight.web.model.leadSecondsOf
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.events.addEventListener
import web.html.HTMLCanvasElement
import web.pointer.POINTER_CANCEL
import web.pointer.POINTER_DOWN
import web.pointer.POINTER_MOVE
import web.pointer.POINTER_UP
import web.pointer.PointerEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Renders the first track of the music in [sourceState] under [timeline], a pill for each note in the pigment of
 * [trackType] across the lane through the timeline's window, with a mark at each measure, over a status bar naming the
 * note [model] selects on a press, whose place and length [editor] changes.
 */
context(config: MusicConfig, editor: NotationEditor, model: NoteEditor)
fun ViewScope.noteEditor(sourceState: Tap<MusicSource?>, trackType: TrackType, timeline: Timeline) = column(modify(Zen, BorderRadius1, OverflowClip)) {
    context(timeline) { timeline() }
    flowBlock(sourceState) { source ->
        val track = source?.tracks?.firstOrNull() ?: return@flowBlock
        // a vertical swipe still scrolls the page, and a sideways one is the canvas's
        val canvasMod = modify(ColorFg(trackType.pigment.color), VoidBg, Width100Pct, Height(CANVAS_HEIGHT), Css.TouchAction.of("pan-y"))
        val canvasElement = canvas { addModifiers(canvasMod) }.unsafeCast<HTMLCanvasElement>()
        noteDrag(canvasElement, source, track, timeline)
        launchEffect("noteEditor") {
            combine(
                canvasElement.resizeFlow(),
                timeline.windowState.flow,
                model.selectedNotePositionState.flow,
                model.shiftTicksState.flow,
                model.stretchTicksState.flow,
            ) { _, window, selected, shiftTicks, stretchTicks ->
                canvasElement.drawNotes(source, track, window, selected, shiftTicks, stretchTicks)
            }.collect()
        }
    }
    noteStatus(sourceState)
}

/**
 * Listens on [canvasElement] for a press of a note of [track] of [source] through the window of [timeline]. A press on
 * the note [model] selects drags it along time once past a threshold, and a press on its anchor stretches it, each by
 * sixteenths from where it stands and within the rest beside it, no shorter than a sixteenth, and its release applies
 * the change through [editor]. A press elsewhere selects the note pressed, or none.
 */
context(editor: NotationEditor, model: NoteEditor)
private fun noteDrag(canvasElement: HTMLCanvasElement, source: MusicSource, track: TrackSource, timeline: Timeline) {
    var pointerId: Int? = null
    var startX = 0.0
    var isDragging = false
    var isStretching = false
    fun noteCanvas() = NoteCanvas(source, track, timeline.windowState.now, canvasElement.width, canvasElement.height)

    canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        val noteCanvas = noteCanvas()
        val selected = model.selectedNotePositionState.now
        // the anchor sits over the next note's start when no rest parts them, and wins
        val isAnchor = selected != null && noteCanvas.isAnchorAt(x, y, selected)
        if (!isAnchor) {
            val notePosition = noteCanvas.notePositionAt(x, y)
            if (notePosition == null || notePosition != selected) {
                model.select(notePosition)
                return@addEventListener
            }
        }
        canvasElement.setPointerCapture(event.pointerId)
        pointerId = event.pointerId
        startX = x
        isDragging = false
        isStretching = isAnchor
    })

    canvasElement.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        if (event.pointerId != pointerId) return@addEventListener
        val dx = event.offsetX * devicePixelRatio - startX
        if (!isDragging && abs(dx) < DRAG_THRESHOLD_PIXELS * devicePixelRatio) return@addEventListener
        isDragging = true
        val notePosition = model.selectedNotePositionState.now ?: return@addEventListener
        val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
        val highest = phrase.restAfterOf(notePosition).ticks / SNAP_TICKS
        val lowest = if (isStretching) {
            val ticks = track.notes.getOrNull(notePosition)?.beats?.ticks ?: return@addEventListener
            -((ticks - SNAP_TICKS).coerceAtLeast(0) / SNAP_TICKS)
        } else {
            -phrase.restBeforeOf(notePosition).ticks / SNAP_TICKS
        }
        val ticks = (noteCanvas().ticksOf(dx) / SNAP_TICKS).roundToInt().coerceIn(lowest, highest) * SNAP_TICKS
        if (isStretching) model.stretch(ticks) else model.shift(ticks)
    })

    fun release(event: PointerEvent, isApplied: Boolean) {
        if (event.pointerId != pointerId) return
        pointerId = null
        val shiftTicks = model.shiftTicksState.now
        val stretchTicks = model.stretchTicksState.now
        val notePosition = model.selectedNotePositionState.now
        val note = notePosition?.let { track.notes.getOrNull(it) }
        val phrase = editor.notationState.now as? Phrase
        if (isApplied && notePosition != null && note != null && phrase != null) {
            if (shiftTicks != 0) editor.update(phrase.shiftNote(notePosition, shiftTicks))
            if (stretchTicks != 0) editor.update(phrase.resizeNote(notePosition, Beats(note.beats.ticks + stretchTicks)))
        }
        model.clearDrag()
    }
    canvasElement.addEventListener(PointerEvent.POINTER_UP, { release(it, true) })
    canvasElement.addEventListener(PointerEvent.POINTER_CANCEL, { release(it, false) })
}

/**
 * Renders a bar of a fixed height for the note of the music in [sourceState] that [model] selects, empty while none is:
 * its name, then a chip for each [NoteLength] and one for a dot, the length it holds lighted, which change its length
 * through [editor].
 */
context(config: MusicConfig, editor: NotationEditor, model: NoteEditor)
private fun ViewScope.noteStatus(sourceState: Tap<MusicSource?>) = flowBlock(
    model.selectedNotePositionState.combine(sourceState) { notePosition, source ->
        notePosition?.let { source?.tracks?.firstOrNull()?.notes?.getOrNull(it) }
    },
    // its place kept whether or not a note is shown, so the editor never changes height
    modify(FlexRow, AlignItemsCenter, PaddingX(1), Height(STATUS_HEIGHT), OverflowClip),
) { note ->
    val notePosition = model.selectedNotePositionState.now ?: return@flowBlock
    val key = sourceState.now?.key ?: return@flowBlock
    val midi = note?.midi ?: return@flowBlock
    val text = config.notationStyleState.tapOf { key.noteStatusText(midi, it) }
    textBlock(text.now, TextSmall).flowText(text, contentScope)

    val length = NoteLength.of(note.beats)
    val labelState = storeOf(length?.label.orEmpty())
    val isDottedState = storeOf(length != null && length.ticks != note.beats.ticks)
    switchMenu(NoteLength.entries.map { it.label }, labelState, Flex1)
    checkChip(isDottedState, "dotted")
    fun resize() {
        val chosen = NoteLength.entries.firstOrNull { it.label == labelState.now } ?: return
        val phrase = editor.notationState.now as? Phrase ?: return
        editor.update(phrase.resizeNote(notePosition, chosen.beatsOf(isDottedState.now)))
    }
    labelState.reactIn(contentScope, 1) { resize() }
    isDottedState.reactIn(contentScope, 1) { resize() }
}

/**
 * Draws each note of [track] of [source] as a pill on its key, over a mark at each measure, through [window]. The one at
 * the note position [selected] is in ink, [shiftTicks] from where it stands and [stretchTicks] longer, with its anchor.
 */
private fun HTMLCanvasElement.drawNotes(
    source: MusicSource,
    track: TrackSource,
    window: TimeWindow,
    selected: Int?,
    shiftTicks: Int,
    stretchTicks: Int,
) {
    sizeToPixels()
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    if (noteCanvas.isEmpty) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val color = readColor()
    context.fillStyle = color

    context.globalAlpha = DisplayStyle.LowOpacity
    val markWidth = MEASURE_MARK_PIXELS * devicePixelRatio
    // each downbeat from the first to the end
    for (measure in 1..source.measureCount + 1) {
        context.fillRect(noteCanvas.xOf(source.measureTickOf(measure)) - markWidth / 2, 0.0, markWidth, height.toDouble())
    }

    context.globalAlpha = 1.0
    val ink = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    track.notes.forEachIndexed { notePosition, note ->
        val key = note.midi ?: return@forEachIndexed
        val isSelected = notePosition == selected
        context.fillStyle = if (isSelected) ink else color
        val tick = if (isSelected) note.tick + shiftTicks else note.tick
        val ticks = if (isSelected) note.beats.ticks + stretchTicks else note.beats.ticks
        context.drawNote(noteCanvas.xOf(tick), noteCanvas.topOf(key), noteCanvas.lengthOf(ticks), noteCanvas.keyHeight)
        context.fill()
        if (!isSelected) return@forEachIndexed
        context.beginPath()
        val radius = ANCHOR_RADIUS_PIXELS * devicePixelRatio
        context.arc(noteCanvas.anchorXOf(tick, ticks), noteCanvas.middleOf(key), radius, 0.0, 2 * PI)
        context.fill()
    }
}

/**
 * The notes of [track] of [source] as a canvas [width] by [height] pixels shows them through [window], from its lowest
 * note to its highest with a key to spare on each side, shared by what draws them and what finds one under a pointer.
 */
private class NoteCanvas(
    private val source: MusicSource,
    private val track: TrackSource,
    private val window: TimeWindow,
    width: Int,
    height: Int,
) {
    private val notes = track.notes
    private val keys = notes.mapNotNull { it.midi }
    val isEmpty get() = keys.isEmpty()
    private val highKey = (keys.maxOrNull() ?: 0) + 1
    val keyHeight = height.toDouble() / (highKey - (keys.minOrNull() ?: 0) + 2)
    private val leadSeconds = leadSecondsOf(source)
    private val pixelsPerSecond = width / window.spanSeconds

    fun xOf(tick: Int) = (leadSeconds + tick * source.secondsPerTick - window.startSeconds) * pixelsPerSecond
    fun lengthOf(ticks: Int) = ticks * source.secondsPerTick * pixelsPerSecond
    fun ticksOf(pixels: Double) = pixels / pixelsPerSecond / source.secondsPerTick
    fun topOf(key: Int) = (highKey - key) * keyHeight
    fun middleOf(key: Int) = topOf(key) + keyHeight / 2

    /** The x of the middle of the anchor of a note at [tick] [ticks] long, just past its end. */
    fun anchorXOf(tick: Int, ticks: Int) = xOf(tick) + lengthOf(ticks) + ANCHOR_RADIUS_PIXELS * devicePixelRatio

    /** Whether [x] and [y] fall within reach of the anchor of the note at [notePosition]. */
    fun isAnchorAt(x: Double, y: Double, notePosition: Int): Boolean {
        val note = notes.getOrNull(notePosition) ?: return false
        val key = note.midi ?: return false
        val reach = ANCHOR_HIT_PIXELS * devicePixelRatio
        return hypot(x - anchorXOf(note.tick, note.beats.ticks), y - middleOf(key)) <= reach
    }

    /** The position of the note whose pill holds [x] and [y], the last drawn where pills overlap, `null` for none. */
    fun notePositionAt(x: Double, y: Double) = notes.indexOfLast { note ->
        val key = note.midi ?: return@indexOfLast false
        val left = xOf(note.tick)
        val top = topOf(key)
        x in left..left + lengthOf(note.beats.ticks) && y in top..top + keyHeight
    }.takeIf { it >= 0 }
}

/** The events of this track that sound a note, each at its note position. */
private val TrackSource.notes get() = events.filter { it.midi != null }

/** Starts a path of a note's pill at [left] and [top], [width] by [height], to fill or stroke. */
private fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (minOf(width, height) / 2).toJsNumber())
}

/** The lengths a note can be given, each labeled as its share of a whole note. */
private enum class NoteLength(val label: String, val ticks: Int) {
    Whole("1/1", Beats.TICKS_PER_BEAT * 4),
    Half("1/2", Beats.TICKS_PER_BEAT * 2),
    Quarter("1/4", Beats.TICKS_PER_BEAT),
    Eighth("1/8", Beats.TICKS_PER_BEAT / 2),
    Sixteenth("1/16", Beats.TICKS_PER_BEAT / 4);

    /** The beats of this length, half again as long when [isDotted]. */
    fun beatsOf(isDotted: Boolean) = Beats(if (isDotted) ticks * 3 / 2 else ticks)

    companion object {
        /** The length [beats] holds, plain or dotted, `null` for any other. */
        fun of(beats: Beats) = entries.firstOrNull { it.ticks == beats.ticks || it.ticks * 3 / 2 == beats.ticks }
    }
}

private const val CANVAS_HEIGHT = 32
private const val DRAG_THRESHOLD_PIXELS = 6.0
private const val SNAP_TICKS = Beats.TICKS_PER_BEAT / 4
private const val ANCHOR_RADIUS_PIXELS = 5.0
private const val ANCHOR_HIT_PIXELS = 16.0
private const val STATUS_HEIGHT = 5
private const val MEASURE_MARK_PIXELS = 2.0
