package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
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
import streetlight.model.music.TrackType
import streetlight.model.music.text.noteStatusText
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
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
import web.pointer.POINTER_DOWN
import web.pointer.PointerEvent

/**
 * Renders the first track of the music in [sourceState] under [timeline], a pill for each note in the pigment of
 * [trackType] across the lane through the timeline's window, with a mark at each measure, over a status bar naming the
 * note [model] selects on a click.
 */
context(config: MusicConfig, model: NoteEditor)
fun ViewScope.noteEditor(sourceState: Tap<MusicSource?>, trackType: TrackType, timeline: Timeline) = column(modify(Zen, BorderRadius1, OverflowClip)) {
    context(timeline) { timeline() }
    flowBlock(sourceState) { source ->
        val track = source?.tracks?.firstOrNull() ?: return@flowBlock
        val canvasElement = canvas { addModifiers(ColorFg(trackType.pigment.color), VoidBg, Width100Pct, Height(CANVAS_HEIGHT)) }
            .unsafeCast<HTMLCanvasElement>()
        canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
            val notes = NoteCanvas(source, track, timeline.windowState.now, canvasElement.width, canvasElement.height)
            model.select(notes.noteIndexAt(event.offsetX * devicePixelRatio, event.offsetY * devicePixelRatio))
        })
        launchEffect("noteEditor") {
            combine(canvasElement.resizeFlow(), timeline.windowState.flow, model.selectedIndexState.flow) { _, window, selected ->
                canvasElement.drawNotes(source, track, window, selected)
            }.collect()
        }
        noteStatus(source, track)
    }
}

/** Renders a bar naming the note of [track] of [source] that [model] selects, empty while none is. */
context(config: MusicConfig, model: NoteEditor)
private fun ViewScope.noteStatus(source: MusicSource, track: TrackSource) {
    val text = model.selectedIndexState.combine(config.notationStyleState) { index, style ->
        index?.let { track.events.getOrNull(it)?.midi }?.let { source.key.noteStatusText(it, style) }.orEmpty()
    }
    textBlock(text.now, modify(TextSmall, Padding(1), Height(STATUS_HEIGHT))).flowText(text, contentScope)
}

/**
 * Draws each note of [track] of [source] as a pill on its key, the one at [selected] in ink, over a mark at each
 * measure, through [window].
 */
private fun HTMLCanvasElement.drawNotes(source: MusicSource, track: TrackSource, window: TimeWindow, selected: Int?) {
    sizeToPixels()
    val notes = NoteCanvas(source, track, window, width, height)
    if (notes.isEmpty) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val color = readColor()
    context.fillStyle = color

    context.globalAlpha = DisplayStyle.LowOpacity
    val markWidth = MEASURE_MARK_PIXELS * devicePixelRatio
    // each downbeat from the first to the end
    for (measure in 1..source.measureCount + 1) {
        context.fillRect(notes.xOf(source.measureTickOf(measure)) - markWidth / 2, 0.0, markWidth, height.toDouble())
    }

    context.globalAlpha = 1.0
    val ink = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    track.events.forEachIndexed { index, event ->
        val key = event.midi ?: return@forEachIndexed
        context.fillStyle = if (index == selected) ink else color
        context.drawNote(notes.xOf(event.tick), notes.topOf(key), notes.lengthOf(event.beats), notes.keyHeight)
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
    private val keys = track.events.mapNotNull { it.midi }
    val isEmpty get() = keys.isEmpty()
    private val highKey = (keys.maxOrNull() ?: 0) + 1
    val keyHeight = height.toDouble() / (highKey - (keys.minOrNull() ?: 0) + 2)
    private val leadSeconds = leadSecondsOf(source)
    private val pixelsPerSecond = width / window.spanSeconds

    fun xOf(tick: Int) = (leadSeconds + tick * source.secondsPerTick - window.startSeconds) * pixelsPerSecond
    fun lengthOf(beats: Beats) = beats.ticks * source.secondsPerTick * pixelsPerSecond
    fun topOf(key: Int) = (highKey - key) * keyHeight

    /** The index of the event whose pill holds [x] and [y], the last drawn where pills overlap, `null` for none. */
    fun noteIndexAt(x: Double, y: Double) = track.events.indexOfLast { event ->
        val key = event.midi ?: return@indexOfLast false
        val left = xOf(event.tick)
        val top = topOf(key)
        x in left..left + lengthOf(event.beats) && y in top..top + keyHeight
    }.takeIf { it >= 0 }
}

/** Starts a path of a note's pill at [left] and [top], [width] by [height], to fill or stroke. */
private fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (minOf(width, height) / 2).toJsNumber())
}

private const val CANVAS_HEIGHT = 32
private const val STATUS_HEIGHT = 4
private const val MEASURE_MARK_PIXELS = 2.0
