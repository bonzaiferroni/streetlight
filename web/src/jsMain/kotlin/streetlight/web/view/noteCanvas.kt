package streetlight.web.view

import koala.modifier.*
import kotlinx.css.Color
import streetlight.model.music.Beats
import streetlight.model.music.ui.MeasureMark
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.NotationEvent
import streetlight.model.music.ui.TrackSource
import streetlight.model.music.ui.measureMarkOf
import streetlight.web.model.TimeWindow
import streetlight.web.model.leadSecondsOf
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.html.HTMLCanvasElement
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.hypot

/**
 * The notes of [track] of [source] as a canvas [width] by [height] pixels shows them through [window], in [rowCount]
 * rows from the top, each note in the row [rowOfEvent] gives it, shared by what draws them and what finds one under a
 * pointer.
 */
internal class NoteCanvas(
    private val source: MusicSource,
    track: TrackSource,
    private val window: TimeWindow,
    width: Int,
    height: Int,
    rowCount: Int,
    private val rowOfEvent: (NotationEvent) -> Int?,
) {
    val notes = track.notes
    val rowHeight = height.toDouble() / rowCount.coerceAtLeast(1)
    // the first event's tick, where a notation's ticks count from
    val origin = track.events.firstOrNull()?.tick ?: 0
    private val leadSeconds = leadSecondsOf(source)
    private val pixelsPerSecond = width / window.spanSeconds

    fun xOf(tick: Int) = (leadSeconds + tick * source.secondsPerTick - window.startSeconds) * pixelsPerSecond
    fun lengthOf(ticks: Int) = ticks * source.secondsPerTick * pixelsPerSecond
    fun ticksOf(pixels: Double) = pixels / pixelsPerSecond / source.secondsPerTick
    fun rowsOf(pixels: Double) = pixels / rowHeight
    fun topOf(row: Int) = row * rowHeight
    fun middleOf(row: Int) = topOf(row) + rowHeight / 2

    /** The row of the note at [notePosition], `null` for none. */
    fun rowOf(notePosition: Int) = notes.getOrNull(notePosition)?.let(rowOfEvent)

    /** The tick of the notation at [x], on the snap grid at or before it. */
    fun tickAt(x: Double): Int {
        val tick = (x / pixelsPerSecond + window.startSeconds - leadSeconds) / source.secondsPerTick - origin
        return floor(tick / SNAP_TICKS).toInt() * SNAP_TICKS
    }

    /** The row at [y]. */
    fun rowAt(y: Double) = floor(y / rowHeight).toInt()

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

/**
 * Draws a mark at each pulse of [source] from its first downbeat to its end through [noteCanvas], in the system color
 * mixed toward the void, each as tall and wide as its weight in the measure.
 */
internal fun HTMLCanvasElement.drawMeasureMarks(noteCanvas: NoteCanvas, source: MusicSource) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    // the system color mixed toward the canvas's ground rather than see-through, so a mark never shows a lane through it
    context.fillStyle = readColorOf(ColorMix(KoalaVar.SystemFg, MEASURE_MARK_PERCENT, KoalaVar.VoidBg))
    context.globalAlpha = 1.0
    // centered on its tick across the middle
    for (tick in 0..source.measureTickOf(source.measureCount + 1) step source.time.pulse.ticks) {
        val mark = measureMarkOf(tick, source.time) ?: continue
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
        context.fillRect(noteCanvas.xOf(tick) - markWidth / 2, (height - markHeight) / 2, markWidth, markHeight)
    }
}

/** Draws each note of [noteCanvas] as a pill in its row, in the canvas's color. */
internal fun HTMLCanvasElement.drawNotes(noteCanvas: NoteCanvas) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = readColor()
    context.globalAlpha = 1.0
    noteCanvas.notes.indices.forEach { context.drawNoteAt(noteCanvas, it) }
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

internal const val CANVAS_HEIGHT = 32
internal const val DRAG_THRESHOLD_PIXELS = 6.0
internal const val SNAP_TICKS = Beats.TICKS_PER_BEAT / 4
private const val SELECTED_ALPHA = 0.5
private const val ANCHOR_RADIUS_PIXELS = 5.0
private const val ANCHOR_HIT_PIXELS = 16.0
private const val BAR_MARK_PIXELS = 4.0
private const val HALF_MARK_PIXELS = 2.0
private const val PULSE_MARK_PIXELS = 1.0
private const val MEASURE_MARK_PERCENT = 25
private const val HALF_MARK_SHARE = 0.25
private const val PULSE_MARK_SHARE = 0.125
