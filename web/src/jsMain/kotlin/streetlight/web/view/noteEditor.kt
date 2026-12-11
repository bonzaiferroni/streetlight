package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.tapOf
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.flowText
import koala.dom.layout.flowBlock
import koala.external.resizeFlow
import koala.modifier.*
import kotlinx.coroutines.flow.merge
import kotlinx.css.px
import kotlinx.html.js.canvas
import streetlight.model.music.Beats
import streetlight.model.music.Interval
import streetlight.model.music.Phrase
import streetlight.model.music.restAfterOf
import streetlight.model.music.restBeforeOf
import streetlight.model.music.repitchNote
import streetlight.model.music.shiftNote
import streetlight.model.music.TrackType
import streetlight.model.music.resizeNote
import streetlight.model.music.text.noteStatusText
import streetlight.model.music.text.scaleMidiNear
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteEditor
import streetlight.web.model.TimeWindow
import streetlight.web.model.TonePlayer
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
fun ViewScope.noteEditor(sourceState: Tap<MusicSource?>, trackType: TrackType, timeline: Timeline) =
    column(modify(Zen, BorderRadius1, OverflowClip)) {
        context(timeline) { timeline() }
        // layers kept through every edit and drawn again, so an edit never shows a blank canvas: the notation, over it the
        // notes sounding, which playback redraws alone, and over both the selection, which a drag redraws alone
        lateinit var notesElement: HTMLCanvasElement
        lateinit var playbackElement: HTMLCanvasElement
        lateinit var selectionElement: HTMLCanvasElement
        column(modify(Gap0, VoidBg)) {
            noteToolbar(sourceState)
            div(modify(PositionRelative, ColorFg(trackType.pigment.color), Height(CANVAS_HEIGHT))) {
                val layerMod = modify(PositionAbsolute, Css.Top.of(0.px), Css.Left.of(0.px), Width100Pct, Height100Pct)
                notesElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
                playbackElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
                // every swipe is the canvas's, as a note drags both ways
                selectionElement = canvas { addModifiers(modify(layerMod, Css.TouchAction.of("none"))) }
                    .unsafeCast<HTMLCanvasElement>()
            }
            noteStatus(sourceState)
        }
        wireNoteDrag(selectionElement, sourceState, timeline, app.get<TonePlayer>())
        launchEffect("noteEditor > notes") {
            merge(notesElement.resizeFlow(), sourceState.flow, timeline.windowState.flow).collect {
                val source = sourceState.now
                val track = source?.tracks?.firstOrNull() ?: return@collect notesElement.sizeToPixels()
                notesElement.drawNotes(source, track, timeline.windowState.now)
            }
        }
        launchEffect("noteEditor > playback") {
            merge(
                playbackElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                editor.playheadState.flow
            ).collect {
                val source = sourceState.now
                val track = source?.tracks?.firstOrNull() ?: return@collect playbackElement.sizeToPixels()
                playbackElement.drawSounding(source, track, timeline.windowState.now, editor.playheadState.now)
            }
        }
        launchEffect("noteEditor > selection") {
            merge(
                selectionElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                model.selectedNotePositionState.flow,
                model.shiftTicksState.flow,
                model.stretchTicksState.flow,
                model.toneState.flow,
            ).collect {
                val source = sourceState.now
                val track = source?.tracks?.firstOrNull() ?: return@collect selectionElement.sizeToPixels()
                selectionElement.drawSelection(
                    source = source,
                    track = track,
                    window = timeline.windowState.now,
                    selected = model.selectedNotePositionState.now,
                    shiftTicks = model.shiftTicksState.now,
                    stretchTicks = model.stretchTicksState.now,
                    tone = model.toneState.now,
                )
            }
        }
    }

/**
 * Listens on [canvasElement] for a press of a note of the music in [sourceState] through the window of [timeline]. A
 * press on the note [model] selects drags it once past a threshold, along the axis it leaves by: along time by
 * sixteenths from where it stands and within the rests beside it, or to the tone of the key's scale nearest the
 * pointer. A press on its anchor stretches it along time, no shorter than a sixteenth. A release applies the change
 * through [editor]. A press elsewhere selects the note pressed, or none. [tones] sounds each note a press selects and each
 * tone a drag reaches.
 */
context(editor: NotationEditor, model: NoteEditor)
private fun wireNoteDrag(
    canvasElement: HTMLCanvasElement,
    sourceState: Tap<MusicSource?>,
    timeline: Timeline,
    tones: TonePlayer,
) {
    var pointerId: Int? = null
    var startX = 0.0
    var startY = 0.0
    // the axis a drag locks to once past the threshold, `null` until then
    var isVertical: Boolean? = null
    var isStretching = false
    fun track() = sourceState.now?.tracks?.firstOrNull()
    fun noteCanvas(): NoteCanvas? {
        val source = sourceState.now ?: return null
        val track = track() ?: return null
        return NoteCanvas(source, track, timeline.windowState.now, canvasElement.width, canvasElement.height)
    }

    canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        val noteCanvas = noteCanvas() ?: return@addEventListener
        val selected = model.selectedNotePositionState.now
        // the selected pill first, so its anchor's reach never takes a short note's drag, then the anchor, which sits
        // over the next note's start when no rest parts them
        val isOnSelected = selected != null && noteCanvas.isNoteAt(x, y, selected)
        val isAnchor = !isOnSelected && selected != null && noteCanvas.isAnchorAt(x, y, selected)
        if (!isOnSelected && !isAnchor) {
            val pressed = noteCanvas.notePositionAt(x, y)
            pressed?.let { track()?.notes?.getOrNull(it)?.midi }?.let { tones.playNotes(listOf(it)) }
            model.select(pressed)
            return@addEventListener
        }
        canvasElement.setPointerCapture(event.pointerId)
        pointerId = event.pointerId
        startX = x
        startY = y
        isVertical = null
        isStretching = isAnchor
    })

    canvasElement.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        if (event.pointerId != pointerId) return@addEventListener
        val dx = event.offsetX * devicePixelRatio - startX
        val dy = event.offsetY * devicePixelRatio - startY
        val vertical = isVertical ?: run {
            if (hypot(dx, dy) < DRAG_THRESHOLD_PIXELS * devicePixelRatio) return@addEventListener
            (!isStretching && abs(dy) > abs(dx)).also { isVertical = it }
        }
        val notePosition = model.selectedNotePositionState.now ?: return@addEventListener
        val noteCanvas = noteCanvas() ?: return@addEventListener
        if (vertical) {
            val key = sourceState.now?.key ?: return@addEventListener
            val midi = track()?.notes?.getOrNull(notePosition)?.midi ?: return@addEventListener
            val tone = key.scaleMidiNear(midi - noteCanvas.keysOf(dy))
            if (tone != (model.toneState.now ?: midi)) tones.playNotes(listOf(tone))
            model.pitch(tone.takeIf { it != midi })
            return@addEventListener
        }
        val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
        val highest = phrase.restAfterOf(notePosition).ticks / SNAP_TICKS
        val lowest = if (isStretching) {
            val ticks = track()?.notes?.getOrNull(notePosition)?.beats?.ticks ?: return@addEventListener
            -((ticks - SNAP_TICKS).coerceAtLeast(0) / SNAP_TICKS)
        } else {
            -phrase.restBeforeOf(notePosition).ticks / SNAP_TICKS
        }
        val ticks = (noteCanvas.ticksOf(dx) / SNAP_TICKS).roundToInt().coerceIn(lowest, highest) * SNAP_TICKS
        if (isStretching) model.stretch(ticks) else model.shift(ticks)
    })

    fun release(event: PointerEvent, isApplied: Boolean) {
        if (event.pointerId != pointerId) return
        pointerId = null
        val shiftTicks = model.shiftTicksState.now
        val stretchTicks = model.stretchTicksState.now
        val tone = model.toneState.now
        val key = sourceState.now?.key
        val notePosition = model.selectedNotePositionState.now
        val note = notePosition?.let { track()?.notes?.getOrNull(it) }
        val phrase = editor.notationState.now as? Phrase
        if (isApplied && notePosition != null && note != null && phrase != null) {
            if (shiftTicks != 0) editor.update(phrase.shiftNote(notePosition, shiftTicks))
            if (stretchTicks != 0) editor.update(
                phrase.resizeNote(
                    notePosition,
                    Beats(note.beats.ticks + stretchTicks)
                )
            )
            if (tone != null && key != null) editor.update(phrase.repitchNote(notePosition, Interval.ofMidi(tone, key)))
        }
        model.clearDrag()
    }
    canvasElement.addEventListener(PointerEvent.POINTER_UP, { release(it, true) })
    canvasElement.addEventListener(PointerEvent.POINTER_CANCEL, { release(it, false) })
}

/**
 * Renders a bar of a fixed height over the canvas, holding the button that plays the music in [sourceState] through
 * [editor] from the note [model] selects, or from the start without one, and stops it while it plays.
 */
context(editor: NotationEditor, model: NoteEditor)
private fun ViewScope.noteToolbar(sourceState: Tap<MusicSource?>) =
    row(modify(AlignItemsCenter, PaddingX(1), Height(BAR_HEIGHT), OverflowClip, ZenBg, Outline)) {
        iconToggle("Play", editor.isPlayingState, SvgFile.PlayerStop.filled, SvgFile.PlayerPlay.filled, {
            val track = sourceState.now?.tracks?.firstOrNull()
            editor.play(model.selectedNotePositionState.now?.let { track?.notes?.getOrNull(it)?.tick })
        })
    }

/**
 * Renders a bar of a fixed height describing the note of the music in [sourceState] that [model] selects, empty while
 * none is.
 */
context(config: MusicConfig, model: NoteEditor)
private fun ViewScope.noteStatus(sourceState: Tap<MusicSource?>) = flowBlock(
    model.selectedNotePositionState.combine(sourceState) { notePosition, source ->
        notePosition?.let { source?.tracks?.firstOrNull()?.notes?.getOrNull(it) }
    },
    // its place kept whether or not a note is shown, so the editor never changes height
    modify(FlexRow, AlignItemsCenter, PaddingX(1), Height(BAR_HEIGHT), OverflowClip),
) { note ->
    val key = sourceState.now?.key ?: return@flowBlock
    val midi = note?.midi ?: return@flowBlock
    val text = config.notationStyleState.tapOf { key.noteStatusText(midi, it) }
    textBlock(text.now, TextSmall).flowText(text, contentScope)
}

/** Draws each note of [track] of [source] as a pill on its key, over a mark at each measure, through [window]. */
private fun HTMLCanvasElement.drawNotes(source: MusicSource, track: TrackSource, window: TimeWindow) {
    sizeToPixels()
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    if (noteCanvas.isEmpty) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = readColor()

    context.globalAlpha = DisplayStyle.LowOpacity
    val markWidth = MEASURE_MARK_PIXELS * devicePixelRatio
    // each downbeat from the first to the end
    for (measure in 1..source.measureCount + 1) {
        context.fillRect(
            noteCanvas.xOf(source.measureTickOf(measure)) - markWidth / 2,
            0.0,
            markWidth,
            height.toDouble()
        )
    }

    context.globalAlpha = 1.0
    for (note in track.notes) {
        val key = note.midi ?: continue
        context.drawNote(
            noteCanvas.xOf(note.tick),
            noteCanvas.topOf(key),
            noteCanvas.lengthOf(note.beats.ticks),
            noteCanvas.keyHeight
        )
        context.fill()
    }
}

/**
 * Draws each note of [track] of [source] sounding at [playhead] in ticks through [window], over where [drawNotes] draws
 * it: a pill in ink, lit for as long as it is held. Draws nothing without [playhead].
 */
private fun HTMLCanvasElement.drawSounding(
    source: MusicSource,
    track: TrackSource,
    window: TimeWindow,
    playhead: Double?
) {
    sizeToPixels()
    if (playhead == null) return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    for (note in track.notes) {
        if (playhead < note.tick || playhead >= note.tick + note.held.ticks) continue
        val key = note.midi ?: continue
        context.drawNote(
            noteCanvas.xOf(note.tick),
            noteCanvas.topOf(key),
            noteCanvas.lengthOf(note.beats.ticks),
            noteCanvas.keyHeight
        )
        context.fill()
    }
}

/**
 * Draws the note of [track] of [source] at the note position [selected] through [window], over where [drawNotes] draws
 * it: a pill in ink at half strength, [shiftTicks] from where it stands, [stretchTicks] longer and on [tone] when given,
 * with its anchor at full strength. Draws nothing without [selected].
 */
private fun HTMLCanvasElement.drawSelection(
    source: MusicSource,
    track: TrackSource,
    window: TimeWindow,
    selected: Int?,
    shiftTicks: Int,
    stretchTicks: Int,
    tone: Int?,
) {
    sizeToPixels()
    val note = selected?.let { track.notes.getOrNull(it) } ?: return
    // a tone past the canvas's keys is drawn off its edge, as the keys hold until the change is applied
    val key = tone ?: note.midi ?: return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    val tick = note.tick + shiftTicks
    val ticks = note.beats.ticks + stretchTicks
    // half seen, so what lies under it shows through
    context.globalAlpha = SELECTED_ALPHA
    context.drawNote(noteCanvas.xOf(tick), noteCanvas.topOf(key), noteCanvas.lengthOf(ticks), noteCanvas.keyHeight)
    context.fill()
    context.globalAlpha = 1.0
    context.beginPath()
    context.arc(
        noteCanvas.anchorXOf(tick, ticks),
        noteCanvas.middleOf(key),
        ANCHOR_RADIUS_PIXELS * devicePixelRatio,
        0.0,
        2 * PI
    )
    context.fill()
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
    fun keysOf(pixels: Double) = pixels / keyHeight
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
    fun notePositionAt(x: Double, y: Double) = notes.indices.lastOrNull { isNoteAt(x, y, it) }

    /** Whether the pill of the note at [notePosition] holds [x] and [y]. */
    fun isNoteAt(x: Double, y: Double, notePosition: Int): Boolean {
        val note = notes.getOrNull(notePosition) ?: return false
        val key = note.midi ?: return false
        val left = xOf(note.tick)
        val top = topOf(key)
        return x in left..left + lengthOf(note.beats.ticks) && y in top..top + keyHeight
    }
}

/** The events of this track that sound a note, each at its note position. */
private val TrackSource.notes get() = events.filter { it.midi != null }

/** Starts a path of a note's pill at [left] and [top], [width] by [height], to fill or stroke. */
private fun CanvasRenderingContext2D.drawNote(left: Double, top: Double, width: Double, height: Double) {
    beginPath()
    roundRect(left, top, width, height, (minOf(width, height) / 2).toJsNumber())
}

private const val CANVAS_HEIGHT = 32
private const val DRAG_THRESHOLD_PIXELS = 6.0
private const val SNAP_TICKS = Beats.TICKS_PER_BEAT / 4
private const val SELECTED_ALPHA = 0.5
private const val ANCHOR_RADIUS_PIXELS = 5.0
private const val ANCHOR_HIT_PIXELS = 16.0
private const val BAR_HEIGHT = 5
private const val MEASURE_MARK_PIXELS = 2.0
