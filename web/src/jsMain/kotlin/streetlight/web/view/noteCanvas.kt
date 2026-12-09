package streetlight.web.view

import kampfire.model.Tap
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.external.resizeFlow
import koala.modifier.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.html.js.canvas
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
import streetlight.web.model.TimeWindow
import streetlight.web.model.Timeline
import streetlight.web.model.leadSecondsOf
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.device.devicePixelRatio
import web.html.HTMLCanvasElement

/**
 * Renders the first track of the music in [sourceState] under the timeline of [model], a pill for each note across the
 * lane through the timeline's window, with a mark at each measure.
 */
context(config: MusicConfig)
fun ViewScope.noteCanvas(sourceState: Tap<MusicSource?>, model: Timeline) = column(modify(Zen, BorderRadius1, OverflowClip)) {
    context(model) { timeline() }
    flowBlock(sourceState) { source ->
        val track = source?.tracks?.firstOrNull() ?: return@flowBlock
        val range = NoteRange(track)
        val canvasElement = canvas { addModifiers(PrimaryFg, VoidBg, Width100Pct, Height(CANVAS_HEIGHT)) }
            .unsafeCast<HTMLCanvasElement>()
        launchEffect("noteCanvas") {
            combine(canvasElement.resizeFlow(), model.windowState.flow) { _, window ->
                canvasElement.drawNotes(source, track, range, window)
            }.collect()
        }
    }
}

/** Draws each note of [track] of [source] on its key in [range] as a pill, over a mark at each measure, through [window]. */
private fun HTMLCanvasElement.drawNotes(source: MusicSource, track: TrackSource, range: NoteRange, window: TimeWindow) {
    sizeToPixels()
    if (range.isEmpty) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val leadSeconds = leadSecondsOf(source)
    val pixelsPerSecond = width / window.spanSeconds
    fun xOf(tick: Int) = (leadSeconds + tick * source.secondsPerTick - window.startSeconds) * pixelsPerSecond
    val keyHeight = height.toDouble() / range.keyCount
    context.fillStyle = readColor()

    context.globalAlpha = DisplayStyle.LowOpacity
    val markWidth = MEASURE_MARK_PIXELS * devicePixelRatio
    // each downbeat from the first to the end
    for (measure in 1..source.measureCount + 1) {
        context.fillRect(xOf(source.measureTickOf(measure)) - markWidth / 2, 0.0, markWidth, height.toDouble())
    }

    context.globalAlpha = 1.0
    for (event in track.events) {
        val key = event.midi ?: continue
        context.drawNote(xOf(event.tick), (range.highKey - key) * keyHeight, event.beats.ticks * source.secondsPerTick * pixelsPerSecond, keyHeight)
        context.fill()
    }
}

/** The keys a canvas of [track] spans: its lowest note to its highest, with a key to spare on each side. */
private class NoteRange(track: TrackSource) {
    private val keys = track.events.mapNotNull { it.midi }
    val isEmpty get() = keys.isEmpty()
    val highKey = (keys.maxOrNull() ?: 0) + 1
    val keyCount = highKey - (keys.minOrNull() ?: 0) + 2
}

/** Starts a path of a note's pill at [left] and [top], [width] by [height], to fill or stroke. */
private fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (minOf(width, height) / 2).toJsNumber())
}

private const val CANVAS_HEIGHT = 32
private const val MEASURE_MARK_PIXELS = 2.0
