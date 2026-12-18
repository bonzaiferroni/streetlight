package streetlight.web.view

import koala.modifier.*
import kotlinx.css.Color
import streetlight.model.music.text.isInScale
import streetlight.model.music.ui.MeasureMark
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.NotationEvent
import streetlight.model.music.ui.TrackSource
import streetlight.model.music.ui.measureMarkOf
import streetlight.web.model.TimeWindow
import streetlight.web.model.notationLeadSecondsOf
import web.canvas.CanvasRenderingContext2D
import web.canvas.CanvasTextAlign
import web.canvas.CanvasTextBaseline
import web.canvas.ID
import web.canvas.left
import web.canvas.middle
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.html.HTMLCanvasElement
import web.html.HTMLElement
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot

/**
 * The notes of [track] of [source] as a canvas [width] by [height] pixels shows them through [window], in [rowCount]
 * rows from the top within the padding [fitRows] leaves above and below, each note in the row [rowOfEvent] gives it,
 * shared by what draws them and what finds one under a pointer.
 */
internal class NoteCanvas(
    private val source: MusicSource,
    track: TrackSource,
    private val window: TimeWindow,
    width: Int,
    height: Int,
    rowCount: Int,
    // the tick a notation's ticks count from, its first event's unless given
    val origin: Int = track.events.firstOrNull()?.tick ?: 0,
    private val rowOfEvent: (NotationEvent) -> Int?,
) {
    val notes = track.notes
    // the canvas's height in units is the one [fitRows] gives it
    val unitPixels = height.toDouble() / boxUnitsOf(rowCount)
    private val padding = unitPixels * LANES_PADDING_UNITS
    val rowHeight = (height - 2 * padding) / rowCount.coerceAtLeast(1)
    private val leadSeconds = notationLeadSecondsOf(source)
    private val pixelsPerSecond = width / window.spanSeconds

    fun xOf(tick: Int) = (leadSeconds + tick * source.secondsPerTick - window.startSeconds) * pixelsPerSecond
    fun lengthOf(ticks: Int) = ticks * source.secondsPerTick * pixelsPerSecond
    fun ticksOf(pixels: Double) = pixels / pixelsPerSecond / source.secondsPerTick
    fun rowsOf(pixels: Double) = pixels / rowHeight
    fun topOf(row: Int) = padding + row * rowHeight
    fun middleOf(row: Int) = topOf(row) + rowHeight / 2

    /** The row of the note at [notePosition], `null` for none. */
    fun rowOf(notePosition: Int) = notes.getOrNull(notePosition)?.let(rowOfEvent)

    /** The tick of the notation at [x], on the grid [snapTicks] apart at or before it. */
    fun tickAt(x: Double, snapTicks: Int): Int {
        val tick = (x / pixelsPerSecond + window.startSeconds - leadSeconds) / source.secondsPerTick - origin
        return floor(tick / snapTicks).toInt() * snapTicks
    }

    /** The row at [y]. */
    fun rowAt(y: Double) = floor((y - padding) / rowHeight).toInt()

    /** The x of the middle of the anchor of a note at [tick] [ticks] long, just past its end. */
    fun anchorXOf(tick: Int, ticks: Int) = xOf(tick) + lengthOf(ticks) + ANCHOR_RADIUS_PIXELS * devicePixelRatio

    /** Whether [x] and [y] fall within reach of the anchor of the note at [notePosition]. */
    fun isAnchorAt(x: Double, y: Double, notePosition: Int): Boolean {
        val note = notes.getOrNull(notePosition) ?: return false
        val row = rowOfEvent(note) ?: return false
        val reach = ANCHOR_HIT_PIXELS * devicePixelRatio
        return hypot(x - anchorXOf(note.tick, note.beats.ticks), y - middleOf(row)) <= reach
    }

    /** The position of the note whose pill holds [x] and [y], the last drawn where pills overlap, `null` for none. */
    fun notePositionAt(x: Double, y: Double) = notes.indices.lastOrNull { isNoteAt(x, y, it) }

    /** Whether the pill of the note at [notePosition] holds [x] and [y]. */
    fun isNoteAt(x: Double, y: Double, notePosition: Int): Boolean {
        val note = notes.getOrNull(notePosition) ?: return false
        val row = rowOfEvent(note) ?: return false
        val left = xOf(note.tick)
        val top = topOf(row)
        return x in left..left + lengthOf(note.beats.ticks) && y in top..top + rowHeight
    }
}

/** Shades the row of each of [keys] outside the scale of [source] through [noteCanvas], in ink at low strength. */
internal fun HTMLCanvasElement.drawScaleLanes(noteCanvas: NoteCanvas, keys: IntRange, source: MusicSource) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    context.globalAlpha = LANE_ALPHA
    for (key in keys) {
        if (source.key.isInScale(key)) continue
        context.fillRect(0.0, noteCanvas.topOf(keys.last - key), width.toDouble(), noteCanvas.rowHeight)
    }
    context.globalAlpha = 1.0
}

/**
 * Draws a mark at each pulse of [source] from its first downbeat to its end through [noteCanvas], in the system color
 * mixed toward the void, each as tall and wide as its weight in the measure, the first downbeat's brighter.
 */
internal fun HTMLCanvasElement.drawMeasureMarks(noteCanvas: NoteCanvas, source: MusicSource) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    // the system color mixed toward the canvas's ground rather than see-through, so a mark never shows a lane through it
    val markColor = readColorOf(ColorMix(KoalaVar.SystemFg, MEASURE_MARK_PERCENT, KoalaVar.VoidBg))
    // the first downbeat brighter, where the pickup gives way to the first measure
    val downbeatColor = readColorOf(ColorMix(KoalaVar.SystemFg, DOWNBEAT_MARK_PERCENT, KoalaVar.VoidBg))
    context.globalAlpha = 1.0
    // centered on its tick across the middle
    for (tick in 0..source.measureTickOf(source.measureCount + 1) step source.meter.pulse.ticks) {
        val mark = measureMarkOf(tick, source.meter) ?: continue
        val markHeight = height * when (mark) {
            MeasureMark.Bar -> 1.0
            MeasureMark.Half -> HALF_MARK_SHARE
            MeasureMark.Pulse -> PULSE_MARK_SHARE
        }
        val markWidth = devicePixelRatio * when (mark) {
            MeasureMark.Bar -> BAR_MARK_PIXELS
            MeasureMark.Half -> HALF_MARK_PIXELS
            MeasureMark.Pulse -> PULSE_MARK_PIXELS
        }
        context.fillStyle = if (tick == 0) downbeatColor else markColor
        context.fillRect(noteCanvas.xOf(tick) - markWidth / 2, (height - markHeight) / 2, markWidth, markHeight)
    }
}

/**
 * Draws each note of [noteCanvas] as a pill in its row, in the canvas's color, with the label [labelOf] gives it at its
 * start a unit in, set as a switch sets its text, in the canvas's font size or smaller to fit the row, cut off at the
 * pill's ends.
 */
internal fun HTMLCanvasElement.drawNotes(noteCanvas: NoteCanvas, labelOf: (NotationEvent) -> String?) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = readColor()
    context.globalAlpha = 1.0
    noteCanvas.notes.indices.forEach { context.drawNoteAt(noteCanvas, it) }

    val style = getComputedStyle(this)
    val fontPixels = style.getPropertyValue("font-size").removeSuffix("px").toDoubleOrNull() ?: 12.0
    val labelPixels = minOf(fontPixels * devicePixelRatio, noteCanvas.rowHeight * LABEL_SHARE)
    context.font = "${ButtonStyle.BtnFontWeight} ${labelPixels}px ${style.getPropertyValue("font-family")}"
    context.textAlign = CanvasTextAlign.left
    context.textBaseline = CanvasTextBaseline.middle
    context.fillStyle = readColorOf(Color(KoalaVar.WhiteFg.toString()))
    noteCanvas.notes.forEachIndexed { notePosition, note ->
        val label = labelOf(note) ?: return@forEachIndexed
        val row = noteCanvas.rowOf(notePosition) ?: return@forEachIndexed
        val left = noteCanvas.xOf(note.tick)
        context.save()
        context.drawNote(left, noteCanvas.topOf(row), noteCanvas.lengthOf(note.beats.ticks), noteCanvas.rowHeight)
        context.clip()
        context.fillShadowedText(label, left + noteCanvas.unitPixels * LABEL_GAP_UNITS, noteCanvas.middleOf(row))
        context.restore()
    }
}

/** Fills [text] at [x] and [y] under the two shadows of [ButtonStyle.BtnTextShadow]. */
private fun CanvasRenderingContext2D.fillShadowedText(text: String, x: Double, y: Double) {
    shadowColor = "rgba(0, 0, 0, 0.8)"
    shadowOffsetX = devicePixelRatio
    shadowOffsetY = devicePixelRatio
    shadowBlur = 2 * devicePixelRatio
    fillText(text, x, y)
    shadowColor = "rgba(0, 0, 0, 0.6)"
    shadowOffsetX = 0.0
    shadowOffsetY = 0.0
    shadowBlur = 6 * devicePixelRatio
    fillText(text, x, y)
}

/**
 * Draws each note of [noteCanvas] sounding at [playhead] in ticks, over where [drawNotes] draws it: a pill in ink, lit
 * for as long as it is held. Draws nothing without [playhead].
 */
internal fun HTMLCanvasElement.drawSounding(noteCanvas: NoteCanvas, playhead: Double?) {
    if (playhead == null) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    noteCanvas.notes.forEachIndexed { notePosition, note ->
        if (playhead >= note.tick && playhead < note.tick + note.held.ticks) context.drawNoteAt(noteCanvas, notePosition)
    }
}

/**
 * Draws the note of [noteCanvas] at the note position [selected], over where [drawNotes] draws it: a pill in ink at half
 * strength, [shiftTicks] from where it stands, [stretchTicks] longer and in [row] when given, with its anchor at full
 * strength. Draws nothing without [selected].
 */
internal fun HTMLCanvasElement.drawSelection(
    noteCanvas: NoteCanvas,
    selected: Int?,
    shiftTicks: Int,
    stretchTicks: Int,
    row: Int?,
) {
    val note = selected?.let { noteCanvas.notes.getOrNull(it) } ?: return
    // a row past the canvas's is drawn off its edge, as the rows hold until the change is applied
    val drawnRow = row ?: noteCanvas.rowOf(selected) ?: return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    val tick = note.tick + shiftTicks
    val ticks = note.beats.ticks + stretchTicks
    // half seen, so what lies under it shows through
    context.globalAlpha = SELECTED_ALPHA
    context.drawNote(noteCanvas.xOf(tick), noteCanvas.topOf(drawnRow), noteCanvas.lengthOf(ticks), noteCanvas.rowHeight)
    context.fill()
    context.globalAlpha = 1.0
    context.beginPath()
    context.arc(
        noteCanvas.anchorXOf(tick, ticks),
        noteCanvas.middleOf(drawnRow),
        ANCHOR_RADIUS_PIXELS * devicePixelRatio,
        0.0,
        2 * PI
    )
    context.fill()
}

/**
 * Draws a note the AddNote tool would place at [tick], [ticks] long, in [row] of [noteCanvas], over what is drawn
 * already: a pill in the canvas's color at half strength.
 */
internal fun HTMLCanvasElement.drawPlacement(noteCanvas: NoteCanvas, tick: Int, ticks: Int, row: Int) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = readColor()
    context.globalAlpha = SELECTED_ALPHA
    context.drawNote(noteCanvas.xOf(tick), noteCanvas.topOf(row), noteCanvas.lengthOf(ticks), noteCanvas.rowHeight)
    context.fill()
    context.globalAlpha = 1.0
}

/**
 * Draws the note of [noteCanvas] at the note position [hovered], over where [drawNotes] draws it: a pill in red, the
 * note a press would remove. Draws nothing without [hovered].
 */
internal fun HTMLCanvasElement.drawHovered(noteCanvas: NoteCanvas, hovered: Int?) {
    hovered ?: return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--red").trim()})"
    context.drawNoteAt(noteCanvas, hovered)
}

/** Fills the pill of the note of [noteCanvas] at [notePosition] in its row, nothing for a note without one. */
private fun CanvasRenderingContext2D.drawNoteAt(noteCanvas: NoteCanvas, notePosition: Int) {
    val note = noteCanvas.notes.getOrNull(notePosition) ?: return
    val row = noteCanvas.rowOf(notePosition) ?: return
    drawNote(noteCanvas.xOf(note.tick), noteCanvas.topOf(row), noteCanvas.lengthOf(note.beats.ticks), noteCanvas.rowHeight)
    fill()
}

/**
 * Sets this element's height to [LANE_UNITS] for each of [rowCount] rows, up to [LANES_MAX_UNITS] in all, with
 * [LANES_PADDING_UNITS] above and below.
 */
internal fun HTMLElement.fitRows(rowCount: Int) = style.setProperty("height", Units(boxUnitsOf(rowCount)).toString())

/** The height in units of a canvas of [rowCount] rows and its padding. */
private fun boxUnitsOf(rowCount: Int) = minOf(rowCount * LANE_UNITS, LANES_MAX_UNITS) + 2 * LANES_PADDING_UNITS

/** The events of this track that sound a note, each at its note position. */
internal val TrackSource.notes get() = events.filter { it.midi != null }

/** The color [color] takes on this canvas, read through its text color so a mix of other colors arrives resolved. */
internal fun HTMLCanvasElement.readColorOf(color: Color): String {
    val before = style.color
    style.color = color.toString()
    val resolved = readColor()
    style.color = before
    return resolved
}

/** Starts a path of a note's pill at [left] and [top], [width] by [height], to fill or stroke. */
internal fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (minOf(width, height) / 2).toJsNumber())
}

internal const val LANE_UNITS = 3
internal const val LANES_MAX_UNITS = 48
private const val LANES_PADDING_UNITS = 1
internal const val DRAG_THRESHOLD_PIXELS = 6.0
private const val LANE_ALPHA = 0.05
private const val SELECTED_ALPHA = 0.5
private const val LABEL_SHARE = 0.6
private const val LABEL_GAP_UNITS = 1
private const val ANCHOR_RADIUS_PIXELS = 5.0
private const val ANCHOR_HIT_PIXELS = 16.0
private const val BAR_MARK_PIXELS = 4.0
private const val HALF_MARK_PIXELS = 2.0
private const val PULSE_MARK_PIXELS = 1.0
private const val MEASURE_MARK_PERCENT = 25
private const val DOWNBEAT_MARK_PERCENT = 60
private const val HALF_MARK_SHARE = 0.25
private const val PULSE_MARK_SHARE = 0.125
