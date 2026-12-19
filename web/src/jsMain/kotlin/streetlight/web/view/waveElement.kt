package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.asWeb
import koala.dom.launchEffect
import koala.modifier.*
import kotlinx.html.canvas
import kotlinx.html.div
import kotlinx.html.js.div
import streetlight.web.model.CHUNK_FRAMES
import streetlight.web.model.ChunkPeaks
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ClipSection
import streetlight.web.model.Wave
import web.cssom.getComputedStyle
import web.animations.awaitAnimationFrame
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.html.HTMLCanvasElement
import web.html.HTMLDivElement
import web.pointer.CLICK
import web.pointer.PointerEvent
import web.events.addEventListener
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Renders the recording [peaks] gives as it records, redrawn each frame across the longer of [MIN_LIVE_SECONDS] and
 * the recording so far, telling [onLevel] its latest loudness, from 0 to 1, and [onSeconds] its length.
 */
fun ViewScope.liveWave(
    peaks: () -> ChunkPeaks?,
    onLevel: (Float) -> Unit,
    onSeconds: (Double) -> Unit,
): HTMLDivElement {
    val element = waveElement(modify(ListenDeckStyle.Wave, ListenDeckStyle.Live))
    val canvas = element.firstElementChild.unsafeCast<HTMLCanvasElement>()
    launchEffect("liveWave") {
        while (true) {
            awaitAnimationFrame()
            val live = peaks() ?: continue
            canvas.drawLive(live)
            onLevel(live.levelOfLast(LEVEL_CHUNKS))
            onSeconds(live.durationSeconds)
        }
    }
    return element
}

/**
 * Renders [wave], each of its [sections] on [grid] in its own color when given, with a playhead at the seconds
 * [position] gives each frame, or none while it gives `null`, and plays from a click through [onSeek].
 */
fun ViewScope.recordedWave(
    wave: Wave,
    position: () -> Double?,
    onSeek: (Double) -> Unit,
    sections: List<ClipSection>? = null,
    grid: BeatGrid? = null,
): HTMLDivElement {
    val element = waveElement(ListenDeckStyle.Wave)
    val canvas = element.firstElementChild.unsafeCast<HTMLCanvasElement>()
    element.addEventListener(PointerEvent.CLICK, { event ->
        val box = element.getBoundingClientRect()
        onSeek((event.clientX - box.left) / box.width * wave.durationSeconds)
    })
    launchEffect("recordedWave") {
        awaitAnimationFrame()
        if (sections != null && grid != null) canvas.drawSections(wave, sections, grid) else canvas.drawWave(wave)
        while (true) {
            awaitAnimationFrame()
            val seconds = position()
            if (seconds == null) element.style.removeProperty(ListenDeckStyle.AtVar)
            else element.style.setProperty(ListenDeckStyle.AtVar, (seconds / wave.durationSeconds).toString())
        }
    }
    return element
}

private fun ViewScope.waveElement(mod: Modifier) = div {
    addModifiers(mod)
    canvas(ListenDeckStyle.Canvas.identifier) { }
    div(ListenDeckStyle.Playhead.identifier) { }
}.asWeb()

/** Draws [wave] across this canvas, each column in the color of the section of [sections] on [grid] it falls in. */
private fun HTMLCanvasElement.drawSections(wave: Wave, sections: List<ClipSection>, grid: BeatGrid) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val peaks = wave.readPeaks(0, wave.frameCount, width)
    val styles = getComputedStyle(this)
    val colors = sections.map { "rgb(${styles.getPropertyValue("--${sectionHueOf(it.group)}")})" }
    val ink = readColor()
    val middle = height / 2.0
    for (column in 0 until width) {
        val seconds = column.toDouble() / width * wave.durationSeconds
        val index = sections.indexOfFirst { seconds >= grid.secondsAt(it.startBeat) && seconds < grid.secondsAt(it.endBeat) }
        context.fillStyle = if (index >= 0) colors[index].toJsString() else ink
        context.drawPeak(column, peaks[column * 2], peaks[column * 2 + 1], middle)
    }
}

/** The seconds of the beat at [index], or of the last beat past the end of the grid. */
private fun BeatGrid.secondsAt(index: Int) = beatSeconds[index.coerceAtMost(beatSeconds.lastIndex)]

/** Draws [peaks] across this canvas, over the longer of [MIN_LIVE_SECONDS] and their length. */
private fun HTMLCanvasElement.drawLive(peaks: ChunkPeaks) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val chunksPerSecond = peaks.sampleRate.toDouble() / CHUNK_FRAMES
    val spanChunks = max(MIN_LIVE_SECONDS * chunksPerSecond, peaks.chunkCount.toDouble())
    val middle = height / 2.0
    context.fillStyle = readColor()
    for (column in 0 until width) {
        val first = (column * spanChunks / width).toInt()
        val last = min(((column + 1) * spanChunks / width).toInt(), peaks.chunkCount)
        if (first >= peaks.chunkCount) break
        var low = 0f
        var high = 0f
        for (chunk in first until max(last, first + 1)) {
            low = min(low, peaks.readLow(chunk))
            high = max(high, peaks.readHigh(chunk))
        }
        context.drawPeak(column, low, high, middle)
    }
}

/** The loudest peak of the last [count] chunks, from 0 to 1. */
private fun ChunkPeaks.levelOfLast(count: Int): Float {
    var level = 0f
    for (chunk in max(0, chunkCount - count) until chunkCount) {
        level = max(level, max(abs(readLow(chunk)), abs(readHigh(chunk))))
    }
    return level.coerceAtMost(1f)
}

/** The seconds a live wave spans at least, so a recording grows across it before it starts to shrink to fit. */
private const val MIN_LIVE_SECONDS = 30.0

/** The chunks a live level reads, about a twentieth of a second. */
private const val LEVEL_CHUNKS = 16
