package streetlight.web.view

import streetlight.model.music.Beats
import streetlight.model.music.text.ChordParser
import streetlight.model.music.ui.ChordEvent
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.model.music.ui.VocalEvent
import streetlight.model.music.ui.slursOf
import streetlight.web.model.NoteFeedback
import streetlight.web.model.SungPitch
import streetlight.web.model.isOnPitchOf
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
import kotlin.math.PI
import kotlin.math.max

/**
 * Draws [feedback] on [track] of [source], parallel to its events, and the [trace] it was scored from, across this
 * canvas in its text color: pitch rising by key and ticks running from the pickup to the end. Each scored note is a
 * faint bar of ink on its key, hollow where it was missed, and a line over it where it was sung, as long as it was held and as
 * high as it was pitched, with a faint arc over each slur, over a mark on each measure and beat. Without [feedback], every note is a faint bar and the trace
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
    context.fillStyle = ink
    context.globalAlpha = expectedAlpha
    context.drawGrid(source, scale, height.toDouble())
    context.strokeStyle = ink
    context.lineWidth = strokeWidth
    for (index in scale.scored) {
        val event = track.events[index]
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
        val event = track.events[index]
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
 * Draws the label of each note of [track] of [source] at its start, in ink and in the canvas's font, on a clear canvas
 * laid over the roll [drawPitchRoll] draws with [feedback]: a chord's name as played, or a note's syllable, the first
 * section's where several share a note.
 */
fun HTMLCanvasElement.drawLabels(source: MusicSource, track: TrackSource, feedback: List<NoteFeedback?>?) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scale = RollScale(source, track, feedback, width, height)
    if (scale.isEmpty) return
    setFont(context)
    context.fillStyle = readInk()
    val syllables = syllablesOf(track)
    val chords = ChordParser(source.key)
    for (index in scale.scored) {
        val event = track.events[index]
        val text = (event as? ChordEvent)?.chord?.let { chords.writeChord(it) } ?: syllables[event.tick] ?: continue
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
        context.beginPath()
        context.arc(scale.xOf(point.tick), scale.yOf(point.key), size / 2, 0.0, 2 * PI)
        context.fill()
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

    fun keyOf(index: Int) = track.events[index].sungMidi?.toDouble() ?: 0.0
    fun sungKeyOf(index: Int) = feedback?.get(index)?.let { keyOf(index) + (it.pitch ?: 0.0) / 100 }
    fun xOf(tick: Double) = (tick - startTick) * tickWidth
    fun yOf(key: Double) = (highKey - key) * keyHeight

    /** The top of the bar of the note at [index], on its key. */
    fun topOf(index: Int) = yOf(keyOf(index)) - keyHeight / 2
}

/**
 * Draws the now line [share] of the way across this canvas in its text color while [isRecording], faint but for a flash
 * on each pulse of [source] at [playhead], and a hint on it for each scored note of [track] due within a measure, on
 * its key in the roll [drawPitchRoll] draws with [feedback], growing until it sounds.
 */
fun HTMLCanvasElement.drawNow(
    source: MusicSource,
    track: TrackSource,
    feedback: List<NoteFeedback?>?,
    share: Double,
    playhead: Double?,
    isRecording: Boolean,
) {
    sizeToPixels()
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val x = share * width
    context.fillStyle = readColor()
    if (isRecording) {
        // a flash on each pulse that fades toward faint before the next
        val pulseTicks = source.time.pulse.ticks.toDouble()
        val flash = playhead?.let { 1 - it.mod(pulseTicks) / pulseTicks } ?: 0.0
        val faint = readFaintAlpha()
        val lineWidth = NOW_LINE_PIXELS * devicePixelRatio
        context.globalAlpha = faint + (1 - faint) * flash * flash
        context.fillRect(x - lineWidth / 2, 0.0, lineWidth, height.toDouble())
    }
    if (playhead != null) {
        val scale = RollScale(source, track, feedback, width, height)
        val lead = source.time.measure.ticks.toDouble()
        val radius = HINT_RADIUS_PIXELS * devicePixelRatio
        context.globalAlpha = HINT_ALPHA
        for (index in scale.scored) {
            val due = track.events[index].tick - playhead
            if (due <= 0 || due > lead) continue
            context.beginPath()
            context.arc(x, scale.yOf(scale.keyOf(index)), radius * (1 - due / lead), 0.0, 2 * PI)
            context.fill()
        }
    }
    context.globalAlpha = 1.0
}

/**
 * Draws the pitch [sung] at [playhead] [share] of the way across this canvas, on its key in the roll [drawPitchRoll]
 * draws of [track] of [source] with [feedback]: a circle in the text color, green while on the pitch of the note held
 * then, fainter for a quieter voice. Draws nothing without [sung] or once it has fallen behind the playhead.
 */
fun HTMLCanvasElement.drawPitchCursor(
    source: MusicSource,
    track: TrackSource,
    feedback: List<NoteFeedback?>?,
    share: Double,
    playhead: Double?,
    sung: SungPitch?,
) {
    sizeToPixels()
    if (playhead == null || sung == null || playhead - sung.tick > CURSOR_STALE_TICKS) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val scale = RollScale(source, track, feedback, width, height)
    if (scale.isEmpty) return
    val held = scale.scored.map { track.events[it] }
        .firstOrNull { playhead >= it.tick && playhead < it.tick + it.held.ticks }
    val isOnPitch = held?.sungMidi?.let { sung.isOnPitchOf(it) } == true
    val loudness = ((sung.rms - QUIET_RMS) / (LOUD_RMS - QUIET_RMS)).coerceIn(0.0, 1.0)
    context.fillStyle = if (isOnPitch) "rgb(${getComputedStyle(this).getPropertyValue("--green").trim()})" else readColor()
    context.globalAlpha = CURSOR_MIN_ALPHA + (1 - CURSOR_MIN_ALPHA) * loudness
    context.beginPath()
    context.arc(share * width, scale.yOf(sung.key), HINT_RADIUS_PIXELS * devicePixelRatio, 0.0, 2 * PI)
    context.fill()
    context.globalAlpha = 1.0
}

/**
 * Fills a mark across the middle of a roll [height] pixels tall on [scale] at each downbeat of [source], a quarter of
 * the height, and a shorter, thinner one at each other pulse, from the pickup to the end.
 */
private fun CanvasRenderingContext2D.drawGrid(source: MusicSource, scale: RollScale, height: Double) {
    val measureTicks = source.time.measure.ticks
    val pulseTicks = source.time.pulse.ticks
    // the pulses counted back from the first downbeat through the pickup
    var tick = source.measureTickOf(0).let { start -> -((-start) / pulseTicks) * pulseTicks }
    while (tick <= source.duration) {
        val isDownbeat = tick.mod(measureTicks) == 0
        val markWidth = (if (isDownbeat) MEASURE_MARK_PIXELS else PULSE_MARK_PIXELS) * devicePixelRatio
        val markHeight = height * if (isDownbeat) MEASURE_MARK_SHARE else MEASURE_MARK_SHARE / 2
        fillRect(scale.xOf(tick.toDouble()) - markWidth / 2, (height - markHeight) / 2, markWidth, markHeight)
        tick += pulseTicks
    }
}

/**
 * Fills each slur of [track] as an arc above its bars on [scale], from the cap of the first to the cap of the last, each
 * end above its own bar and the middle above the highest it holds, thinning toward the ends.
 */
private fun CanvasRenderingContext2D.drawSlurs(track: TrackSource, scale: RollScale) {
    val gap = scale.keyHeight * SLUR_GAP_KEYS
    val thickness = SLUR_PIXELS * devicePixelRatio
    for (slur in scale.slurs) {
        val held = (slur.start..slur.end).filter { track.events[it].isScored }
        if (held.isEmpty()) continue
        val first = track.events[held.first()]
        val last = track.events[held.last()]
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
private const val NOW_LINE_PIXELS = 2.0
private const val MEASURE_MARK_PIXELS = 4.0
private const val PULSE_MARK_PIXELS = 2.0
private const val MEASURE_MARK_SHARE = 0.25
private const val HINT_RADIUS_PIXELS = 8.0
private const val HINT_ALPHA = 0.5
private const val CURSOR_MIN_ALPHA = 0.2
// an eighth, past which the voice has gone quiet
private const val CURSOR_STALE_TICKS = Beats.TICKS_PER_BEAT / 2
private const val HIT_ALPHA = 0.5
private const val QUIET_RMS = 0.01
private const val LOUD_RMS = 0.1
private const val MIN_DOT_PIXELS = 1.0
private const val MAX_DOT_PIXELS = 10.0
