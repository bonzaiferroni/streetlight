package streetlight.web.view

import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.NoteEvent
import streetlight.model.music.ui.TrackSource
import streetlight.model.music.ui.VocalEvent
import streetlight.model.music.ui.slursOf
import streetlight.web.model.NoteFeedback
import streetlight.web.model.SungPitch
import streetlight.web.model.isScored
import web.canvas.CanvasRenderingContext2D
import web.canvas.CanvasTextAlign
import web.canvas.CanvasTextBaseline
import web.canvas.ID
import web.canvas.left
import web.canvas.middle
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.html.HTMLCanvasElement
import kotlin.math.max

/**
 * Draws [feedback] on [track] of [source], parallel to its events, and the [trace] it was scored from, across this
 * canvas in its text color: pitch rising by key and ticks running from the pickup to the end. Each scored note is a
 * faint bar of ink on its key, hollow where it was missed, and a line over it where it was sung, as long as it was held and as
 * high as it was pitched, with a faint arc over each slur. Without [feedback], every note is a faint bar and the trace
 * stands out.
 */
fun HTMLCanvasElement.drawPitchRoll(
    source: MusicSource,
    track: TrackSource,
    feedback: List<NoteFeedback?>?,
    trace: List<SungPitch> = emptyList(),
) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scale = RollScale(source, track, feedback, width, height)
    if (scale.isEmpty) return
    val keyHeight = scale.keyHeight
    val lineHeight = max(keyHeight / 3, devicePixelRatio * 2)
    val strokeWidth = devicePixelRatio * 2

    val color = readColor()
    // the notes expected in the ink, dimmer than a faint thing, as the ink is brighter than the color
    val ink = readInk()
    val expectedAlpha = readFaintAlpha() * EXPECTED_DIMMING
    context.strokeStyle = ink
    context.lineWidth = strokeWidth
    for (index in scale.scored) {
        val event = track.events[index] as NoteEvent
        val left = scale.xOf(event.tick.toDouble())
        val top = scale.topOf(index)
        val length = event.held.ticks * scale.tickWidth
        context.fillStyle = ink
        context.globalAlpha = expectedAlpha
        val sung = feedback?.get(index)
        // a missed note only outlined
        if (feedback != null && sung == null) {
            context.drawBar(left, top, length, keyHeight, strokeWidth)
            context.stroke()
        } else {
            context.drawNote(left, top, length, keyHeight)
            context.fill()
        }
        if (sung == null) continue
        context.globalAlpha = 1.0
        context.fillStyle = color
        val sungKey = scale.sungKeyOf(index) ?: continue
        val sungLeft = scale.xOf((event.tick + sung.time).toDouble())
        context.drawNote(sungLeft, scale.yOf(sungKey) - lineHeight / 2, sung.ticks * scale.tickWidth, lineHeight)
        context.fill()
    }
    context.fillStyle = ink
    context.globalAlpha = expectedAlpha
    context.drawSlurs(track, scale)
    context.globalAlpha = 1.0
    drawPitchTrace(source, track, feedback, trace)
}

/**
 * Draws the notes of [track] of [source] as a take goes, on a clear canvas laid under the roll [drawPitchRoll] draws
 * with [feedback]: those at [hits] in green, and those [sounding] brighter.
 */
fun HTMLCanvasElement.drawLiveNotes(
    source: MusicSource,
    track: TrackSource,
    feedback: List<NoteFeedback?>?,
    sounding: List<Int>,
    hits: Set<Int>,
) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scale = RollScale(source, track, feedback, width, height)
    if (scale.isEmpty) return
    val ink = readInk()
    val green = "rgb(${getComputedStyle(this).getPropertyValue("--green").trim()})"
    fun drawFill(index: Int, color: String, alpha: Double) {
        val event = track.events[index] as NoteEvent
        context.drawNote(scale.xOf(event.tick.toDouble()), scale.topOf(index), event.held.ticks * scale.tickWidth, scale.keyHeight)
        context.fillStyle = color
        context.globalAlpha = alpha
        context.fill()
    }
    hits.forEach { drawFill(it, green, HIT_ALPHA) }
    sounding.filter { track.events[it].isScored }.forEach { drawFill(it, ink, SOUNDING_ALPHA) }
    context.globalAlpha = 1.0
}

/**
 * Draws the syllable of each note of [track] of [source] at its start, in ink and in the canvas's font, the first
 * section's where several share a note, on a clear canvas laid over the roll [drawPitchRoll] draws with [feedback].
 */
fun HTMLCanvasElement.drawSyllables(source: MusicSource, track: TrackSource, feedback: List<NoteFeedback?>?) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scale = RollScale(source, track, feedback, width, height)
    if (scale.isEmpty) return
    setFont(context)
    context.fillStyle = readInk()
    val syllables = syllablesOf(track)
    for (index in scale.scored) {
        val event = track.events[index]
        val text = syllables[event.tick] ?: continue
        context.drawSyllable(text, scale.xOf(event.tick.toDouble()), scale.topOf(index), event.beats.ticks * scale.tickWidth, scale.keyHeight)
    }
}

/**
 * Draws the points of [trace] from [fromIndex] on over a roll [drawPitchRoll] drew of [track] of [source] with
 * [feedback], so a trace that grows adds only its new points.
 */
fun HTMLCanvasElement.drawPitchTrace(
    source: MusicSource,
    track: TrackSource,
    feedback: List<NoteFeedback?>?,
    trace: List<SungPitch>,
    fromIndex: Int = 0,
) {
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scale = RollScale(source, track, feedback, width, height)
    if (scale.isEmpty) return
    context.fillStyle = readColor()
    // faint under scored notes, which say what it amounted to
    context.globalAlpha = if (feedback == null) 1.0 else readFaintAlpha()
    for (index in fromIndex until trace.size) {
        val point = trace[index]
        // growing with loudness, from the faintest the trace keeps to a full voice
        val share = ((point.rms - QUIET_RMS) / (LOUD_RMS - QUIET_RMS)).coerceIn(0.0, 1.0)
        val size = (MIN_DOT_PIXELS + share * (MAX_DOT_PIXELS - MIN_DOT_PIXELS)) * devicePixelRatio
        context.fillRect(scale.xOf(point.tick) - size / 2, scale.yOf(point.key) - size / 2, size, size)
    }
    context.globalAlpha = 1.0
}

/**
 * Where a roll of [track] of [source] with [feedback] places ticks and keys across [width] by [height] pixels, the
 * ticks from the pickup to the end and the keys from the lowest note expected or sung to the highest.
 */
private class RollScale(
    source: MusicSource,
    private val track: TrackSource,
    private val feedback: List<NoteFeedback?>?,
    width: Int,
    height: Int,
) {
    val scored = track.events.indices.filter { track.events[it].isScored }
    private val keys = scored.flatMap { listOfNotNull(keyOf(it), sungKeyOf(it)) }
    val isEmpty get() = keys.isEmpty()

    val slurs = track.slursOf()

    // a key to spare above and below, so the outermost notes keep their whole height, and one more above for slurs
    private val highKey = (keys.maxOrNull() ?: 0.0) + if (slurs.isEmpty()) 1 else 2
    val keyHeight = height / (highKey - (keys.minOrNull() ?: 0.0) + 1)
    private val startTick = source.measureTickOf(0)
    val tickWidth = width.toDouble() / (source.duration - startTick)

    fun keyOf(index: Int) = (track.events[index] as NoteEvent).midi?.toDouble() ?: 0.0
    fun sungKeyOf(index: Int) = feedback?.get(index)?.let { keyOf(index) + it.pitch / 100 }
    fun xOf(tick: Double) = (tick - startTick) * tickWidth
    fun yOf(key: Double) = (highKey - key) * keyHeight

    /** The top of the bar of the note at [index], on its key. */
    fun topOf(index: Int) = yOf(keyOf(index)) - keyHeight / 2
}

/**
 * Fills each slur of [track] as an arc above its bars on [scale], from the cap of the first to the cap of the last, each
 * end above its own bar and the middle above the highest it holds, thinning toward the ends.
 */
private fun CanvasRenderingContext2D.drawSlurs(track: TrackSource, scale: RollScale) {
    val gap = scale.keyHeight * SLUR_GAP_KEYS
    val thickness = SLUR_PIXELS * devicePixelRatio
    for (slur in scale.slurs) {
        val held = (slur.start..slur.end).filter { (track.events[it] as? NoteEvent)?.midi != null }
        if (held.isEmpty()) continue
        val first = track.events[held.first()] as NoteEvent
        val last = track.events[held.last()] as NoteEvent
        val capInset = scale.keyHeight / 2
        val startX = scale.xOf(first.tick.toDouble()) + minOf(capInset, first.held.ticks * scale.tickWidth / 2)
        val endX = scale.xOf((last.tick + last.held.ticks).toDouble()) - minOf(capInset, last.held.ticks * scale.tickWidth / 2)
        val startY = scale.topOf(held.first()) - gap
        val endY = scale.topOf(held.last()) - gap
        val peak = held.minOf { scale.topOf(it) } - gap - scale.keyHeight * SLUR_RISE_KEYS
        // a quadratic curve passes through the middle of its ends and twice its control, over four
        val controlY = 2 * peak - (startY + endY) / 2
        val midX = (startX + endX) / 2
        beginPath()
        moveTo(startX, startY)
        quadraticCurveTo(midX, controlY, endX, endY)
        quadraticCurveTo(midX, controlY + 2 * thickness, startX, startY)
        fill()
    }
}

/** The syllable sung at each tick of [track], the first section's where several share it. */
private fun syllablesOf(track: TrackSource) = track.events.filterIsInstance<VocalEvent>()
    .filter { it.text != null }.groupBy { it.tick }.mapValues { it.value.first().text.orEmpty() }

/** Sets the font of [context] to this canvas's, sized to its pixels, text set from its start and centered on its line. */
private fun HTMLCanvasElement.setFont(context: CanvasRenderingContext2D) {
    val style = getComputedStyle(this)
    val fontPixels = style.getPropertyValue("font-size").removeSuffix("px").toDoubleOrNull() ?: 12.0
    context.font = "${fontPixels * devicePixelRatio}px ${style.getPropertyValue("font-family")}"
    context.textAlign = CanvasTextAlign.left
    context.textBaseline = CanvasTextBaseline.middle
}

/** The ink of this canvas's theme, to draw in. */
private fun HTMLCanvasElement.readInk() = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"

/**
 * Starts a path of a note's bar at [left] and [top], [length] by [height], inset by half [strokeWidth] so a stroke's
 * outer edge meets the bar's.
 */
private fun CanvasRenderingContext2D.drawBar(left: Double, top: Double, length: Double, height: Double, strokeWidth: Double) =
    drawNote(left + strokeWidth / 2, top + strokeWidth / 2, length - strokeWidth, height - strokeWidth)

/**
 * Draws [text] at the start of a bar at [left] and [top], [length] by [height], cut off at the bar's ends so a long
 * syllable keeps out of its neighbors.
 */
private fun CanvasRenderingContext2D.drawSyllable(text: String, left: Double, top: Double, length: Double, height: Double) {
    save()
    beginPath()
    rect(left, top, length, height)
    clip()
    fillText(text, left + SYLLABLE_GAP_PIXELS * devicePixelRatio, top + height / 2)
    restore()
}

/** The opacity the theme gives faint things. */
private fun HTMLCanvasElement.readFaintAlpha() =
    getComputedStyle(this).getPropertyValue("--opacity-low").toDoubleOrNull() ?: 0.5

/** Starts a path of a note's pill at [left] and [top], [width] by [height], to fill or stroke. */
private fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (minOf(width, height) / 2).toJsNumber())
}

private const val SYLLABLE_GAP_PIXELS = 4.0
private const val EXPECTED_DIMMING = 0.6
private const val SOUNDING_ALPHA = 0.4
private const val SLUR_GAP_KEYS = 0.25
private const val SLUR_RISE_KEYS = 0.6
private const val SLUR_PIXELS = 2.0
private const val HIT_ALPHA = 0.5
private const val QUIET_RMS = 0.01
private const val LOUD_RMS = 0.1
private const val MIN_DOT_PIXELS = 1.0
private const val MAX_DOT_PIXELS = 10.0
