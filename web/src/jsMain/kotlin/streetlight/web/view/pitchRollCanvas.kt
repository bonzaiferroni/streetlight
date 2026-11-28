package streetlight.web.view

import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.NoteEvent
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.NoteFeedback
import streetlight.web.model.isScored
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.html.HTMLCanvasElement
import kotlin.math.max

/**
 * Draws [feedback] on [track] of [source], parallel to its events, across this canvas in its text color: pitch rising
 * by key and ticks running from the pickup to the end. Each scored note is a faint bar on its key, hollow where it was
 * missed, and a line over it where it was sung, as long as it was held and as high as it was pitched.
 */
fun HTMLCanvasElement.drawPitchRoll(source: MusicSource, track: TrackSource, feedback: List<NoteFeedback?>) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scored = track.events.indices.filter { track.events[it].isScored }
    fun keyOf(index: Int) = (track.events[index] as NoteEvent).midi?.toDouble() ?: 0.0
    fun sungKeyOf(index: Int) = feedback[index]?.let { keyOf(index) + it.pitch / 100 }
    val keys = scored.flatMap { listOfNotNull(keyOf(it), sungKeyOf(it)) }
    if (keys.isEmpty()) return

    // a key to spare above and below, so the outermost notes keep their whole height
    val highKey = keys.max() + 1
    val keyHeight = height / (highKey - keys.min() + 1)
    val startTick = source.measureTickOf(0)
    val tickWidth = width.toDouble() / (source.duration - startTick)
    val lineHeight = max(keyHeight / 3, devicePixelRatio * 2)
    val strokeWidth = devicePixelRatio * 2
    fun xOf(tick: Int) = (tick - startTick) * tickWidth
    fun yOf(key: Double) = (highKey - key) * keyHeight

    val color = readColor()
    context.fillStyle = color
    context.strokeStyle = color
    context.lineWidth = strokeWidth
    val faintAlpha = getComputedStyle(this).getPropertyValue("--opacity-low").toDoubleOrNull() ?: 0.5
    for (index in scored) {
        val event = track.events[index]
        val left = xOf(event.tick)
        val top = yOf(keyOf(index)) - keyHeight / 2
        val length = event.beats.ticks * tickWidth
        // inset by half the stroke, so its outer edge meets the bar's
        context.drawNote(left + strokeWidth / 2, top + strokeWidth / 2, length - strokeWidth, keyHeight - strokeWidth)
        context.globalAlpha = faintAlpha
        val sung = feedback[index]
        if (sung != null) {
            context.fill()
            // over the fill, a border halfway between it and a sung note
            context.globalAlpha = 0.5
        }
        context.stroke()
        if (sung == null) continue
        context.globalAlpha = 1.0
        val sungKey = sungKeyOf(index) ?: continue
        context.drawNote(xOf(event.tick + sung.time), yOf(sungKey) - lineHeight / 2, sung.ticks * tickWidth, lineHeight)
        context.fill()
    }
    context.globalAlpha = 1.0
}

/** Starts a path of a note's rounded bar at [left] and [top], [width] by [height], to fill or stroke. */
private fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (NOTE_RADIUS_PIXELS * devicePixelRatio).toJsNumber())
}

private const val NOTE_RADIUS_PIXELS = 2.0
