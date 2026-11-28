package streetlight.web.view

import streetlight.web.model.Wave
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.html.HTMLCanvasElement
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws [wave] from [startFrame] until [endFrame] across this canvas in its text color, sized to its pixels, the whole
 * of it by default.
 */
fun HTMLCanvasElement.drawWave(wave: Wave, startFrame: Int = 0, endFrame: Int = wave.frameCount) {
    sizeToPixels()
    drawPeaks(wave, startFrame.coerceAtLeast(0), endFrame, 0, width)
}

/**
 * Draws the peaks of [wave] from [startFrame] until [endFrame] across the columns of this canvas from [firstColumn]
 * until [lastColumn], in its text color.
 */
fun HTMLCanvasElement.drawPeaks(wave: Wave, startFrame: Int, endFrame: Int, firstColumn: Int, lastColumn: Int) {
    if (lastColumn <= firstColumn) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val peaks = wave.readPeaks(startFrame, min(endFrame, wave.frameCount), lastColumn - firstColumn)
    val middle = height / 2.0
    context.fillStyle = readColor()
    for (column in 0 until lastColumn - firstColumn) {
        context.drawPeak(firstColumn + column, peaks[column * 2], peaks[column * 2 + 1], middle)
    }
}

/** Sizes the drawing surface to the device's pixels, which also clears it. */
fun HTMLCanvasElement.sizeToPixels() {
    val rect = getBoundingClientRect()
    width = (rect.width * devicePixelRatio).roundToInt()
    height = (rect.height * devicePixelRatio).roundToInt()
}

/** The text color of this canvas, to draw in. */
fun HTMLCanvasElement.readColor() = getComputedStyle(this).getPropertyValue("color").toJsString()

/** Draws a bar from the [low] to the [high] peak of [column], about [middle]. */
fun CanvasRenderingContext2D.drawPeak(column: Int, low: Float, high: Float, middle: Double) {
    val top = middle - high * middle
    val bottom = middle - low * middle
    fillRect(column.toDouble(), top, 1.0, max(bottom - top, 1.0))
}
