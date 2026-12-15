package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.tapOf
import koala.SvgFile
import koala.dom.ViewScope
import koala.page.Id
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
import streetlight.model.music.MelodyInstrument
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import streetlight.model.music.restAfterOf
import streetlight.model.music.restBeforeOf
import streetlight.model.music.restBeatsAt
import streetlight.model.music.restStartAt
import streetlight.model.music.addMeasure
import streetlight.model.music.addNote
import streetlight.model.music.isLastMeasureEmpty
import streetlight.model.music.removeMeasure
import streetlight.model.music.removeNote
import streetlight.model.music.trimmedPickup
import streetlight.model.music.withPickupBeats
import streetlight.model.music.repitchNote
import streetlight.model.music.shiftNote
import streetlight.model.music.TrackType
import streetlight.model.music.resizeNote
import streetlight.model.music.text.isInScale
import streetlight.model.music.text.noteStatusText
import streetlight.model.music.text.snapMidi
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.MelodyEditor
import streetlight.web.model.NoteListener
import streetlight.web.model.getNoteListener
import streetlight.web.model.NoteEditorTool
import streetlight.web.model.MelodyPlacement
import streetlight.web.model.TimeWindow
import streetlight.web.model.TonePlayer
import streetlight.web.model.Timeline
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.events.addEventListener
import web.html.HTMLCanvasElement
import web.html.HTMLElement
import web.pointer.POINTER_CANCEL
import web.pointer.POINTER_DOWN
import web.pointer.POINTER_LEAVE
import web.pointer.POINTER_MOVE
import web.pointer.POINTER_UP
import web.pointer.PointerEvent
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Renders the first track of the music in [sourceState] under [timeline], a pill for each note in the pigment of
 * [trackType] across the lane through the timeline's window, with a mark at each measure, over a status bar naming the
 * note [model] selects on a press, whose place and length [editor] changes. The listener of the notation [notationId]
 * adds notes sung or played.
 */
context(config: MusicConfig, editor: NotationEditor, model: MelodyEditor)
fun ViewScope.melodyEditor(
    notationId: NotationId,
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    timeline: Timeline,
) =
    column(modify(Zen, BorderRadius1, OverflowClip)) {
        val listener = app.getNoteListener(
            contentScope,
            config,
            sourceState,
            editor.notationState.tapOf { it as? Phrase },
            editor.maxLengthState,
        )
        val outlineMod = Outline(1.px, KoalaVar.Ink.opacity(.1))
        context(timeline) { timeline() }
        // layers kept through every edit and drawn again, so an edit never shows a blank canvas: the notation, over it the
        // notes sounding, which playback redraws alone, and over both the selection, which a drag redraws alone
        lateinit var lanesElement: HTMLElement
        lateinit var notesElement: HTMLCanvasElement
        lateinit var playbackElement: HTMLCanvasElement
        lateinit var selectionElement: HTMLCanvasElement
        column(modify(Gap0, VoidBg, BorderRadius1, OverflowClip, Border(2.px, KoalaVar.Ink.opacity(.05) ))) {
            melodyToolbar(
                Id("listener-$notationId"),
                listener,
                sourceState,
                trackType,
                modify(Height(5), CardBg, MoonShadow, outlineMod),
            )
            lanesElement = div(modify(PositionRelative, ColorFg(trackType.pigment.color), TextSmall)) {
                val layerMod = modify(PositionAbsolute, Css.Top.of(0.px), Css.Left.of(0.px), Width100Pct, Height100Pct)
                notesElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
                playbackElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
                // every swipe is the canvas's, as a note drags both ways
                selectionElement = canvas { addModifiers(modify(layerMod, Css.TouchAction.of("none"))) }
                    .unsafeCast<HTMLCanvasElement>()
            }
            // sized as it is built, so the editor never grows a frame later
            sourceState.now?.let { source ->
                source.targetTrack?.let { lanesElement.fitRows(melodyKeysOf(source, it).count()) }
            }
            flowBlock(model.toolState, modify(ZenBg, MoonShadow, Height(4), outlineMod)) { tool ->
                if (tool == NoteEditorTool.AddNote) addStatus(sourceState, trackType, timeline, notesElement, config.timeSnapState)
                else melodyStatus(sourceState)
            }
        }
        wireNoteDrag(selectionElement, sourceState, timeline, app.get<TonePlayer>())
        launchEffect("melodyEditor > notes") {
            merge(
                notesElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                config.notationStyleState.flow,
            ).collect {
                val source = sourceState.now
                val track = source?.targetTrack ?: return@collect notesElement.sizeToPixels()
                val keys = melodyKeysOf(source, track)
                lanesElement.fitRows(keys.count())
                notesElement.sizeToPixels()
                val noteCanvas = notesElement.melodyCanvasOf(source, track, timeline.windowState.now, keys)
                notesElement.drawScaleLanes(noteCanvas, keys, source)
                notesElement.drawMeasureMarks(noteCanvas, source)
                val style = config.notationStyleState.now
                notesElement.drawNotes(noteCanvas) { event -> event.midi?.let { source.key.noteStatusText(it, style) } }
            }
        }
        launchEffect("melodyEditor > playback") {
            merge(
                playbackElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                editor.playheadState.flow
            ).collect {
                playbackElement.sizeToPixels()
                val source = sourceState.now ?: return@collect
                val track = source.targetTrack ?: return@collect
                val noteCanvas = playbackElement.melodyCanvasOf(source, track, timeline.windowState.now)
                playbackElement.drawSounding(noteCanvas, editor.playheadState.now)
            }
        }
        launchEffect("melodyEditor > selection") {
            merge(
                selectionElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                model.selectedNotePositionState.flow,
                model.shiftTicksState.flow,
                model.stretchTicksState.flow,
                model.toneState.flow,
                model.placementState.flow,
                model.hoveredNotePositionState.flow,
            ).collect {
                selectionElement.sizeToPixels()
                val source = sourceState.now ?: return@collect
                val track = source.targetTrack ?: return@collect
                val keys = melodyKeysOf(source, track)
                val noteCanvas = selectionElement.melodyCanvasOf(source, track, timeline.windowState.now, keys)
                selectionElement.drawSelection(
                    noteCanvas = noteCanvas,
                    selected = model.selectedNotePositionState.now,
                    shiftTicks = model.shiftTicksState.now,
                    stretchTicks = model.stretchTicksState.now,
                    row = model.toneState.now?.let { keys.last - it },
                )
                model.placementState.now?.let { placement ->
                    selectionElement.drawPlacement(
                        noteCanvas,
                        noteCanvas.origin + placement.tick,
                        placement.beats.ticks,
                        keys.last - placement.midi,
                    )
                }
                selectionElement.drawHovered(noteCanvas, model.hoveredNotePositionState.now)
            }
        }
    }

/**
 * Listens on [canvasElement] for a press of a note of the music in [sourceState] through the window of [timeline]. A
 * press on the note [model] selects drags it once past a threshold, along the axis it leaves by: along time by
 * sixteenths from where it stands and within the rests beside it, or to the tone of the key's scale nearest the
 * pointer. A press on its anchor stretches it along time, no shorter than a sixteenth. A release applies the change
 * through [editor]. A press elsewhere selects the note pressed, or none. With a tool in hand, a press uses it instead,
 * and a pointer passing shows what it would change: the AddNote tool places a note at a rest, the RemoveNote tool
 * removes the note pressed. [tones] sounds each note a press selects or places and each tone a drag reaches.
 */
context(config: MusicConfig, editor: NotationEditor, model: MelodyEditor)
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
    fun track() = sourceState.now?.targetTrack
    fun noteCanvas(): NoteCanvas? {
        val source = sourceState.now ?: return null
        val track = track() ?: return null
        return canvasElement.melodyCanvasOf(source, track, timeline.windowState.now)
    }

    // the note the AddNote tool would place over a rest at [x] and [y], centered on [x] but kept within the rest, cut
    // short only where the rest is shorter than it; none off a rest
    fun placementAt(x: Double, y: Double): MelodyPlacement? {
        val source = sourceState.now ?: return null
        val phrase = editor.notationState.now as? Phrase ?: return null
        val track = track() ?: return null
        val keys = melodyKeysOf(source, track)
        val noteCanvas = canvasElement.melodyCanvasOf(source, track, timeline.windowState.now, keys)
        val snapTicks = config.timeSnapState.now.beats.ticks
        // read over a measure of pickup, so a note may be placed before the downbeat
        val padded = phrase.withPickupBeats(source.time.measure)
        val pad = padded.downbeat.ticks - phrase.downbeat.ticks
        val pointerTick = noteCanvas.tickAt(x, snapTicks) + pad
        val restStart = padded.restStartAt(pointerTick) ?: return null
        val restEnd = pointerTick + padded.restBeatsAt(pointerTick).ticks
        val beats = model.addBeatsState.now?.ticks ?: source.time.measure.ticks
        val centered = noteCanvas.tickAt(x - noteCanvas.lengthOf(beats) / 2, snapTicks) + pad
        val tick = centered.coerceAtMost(restEnd - beats).coerceAtLeast(restStart)
        val midi = source.key.snapMidi((keys.last - noteCanvas.rowAt(y)).toDouble(), config.pitchSnapState.now)
        return MelodyPlacement(tick - pad, Beats(minOf(beats, restEnd - tick)), midi)
    }

    canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        if (model.toolState.now == NoteEditorTool.AddNote) {
            val placement = placementAt(x, y) ?: return@addEventListener
            val source = sourceState.now ?: return@addEventListener
            val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
            val padded = phrase.withPickupBeats(source.time.measure)
            val tick = placement.tick + padded.downbeat.ticks - phrase.downbeat.ticks
            val interval = Interval.ofMidi(placement.midi, source.key)
            editor.update(padded.addNote(tick, placement.beats, interval).trimmedPickup())
            tones.playNotes(listOf(placement.midi))
            model.place(null)
            return@addEventListener
        }
        if (model.toolState.now == NoteEditorTool.RemoveNote) {
            val notePosition = noteCanvas()?.notePositionAt(x, y) ?: return@addEventListener
            val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
            editor.update(phrase.removeNote(notePosition).trimmedPickup())
            model.hoverNote(null)
            return@addEventListener
        }
        if (model.toolState.now != null) return@addEventListener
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

    // with a tool in hand, a pointer passing over the canvas shows what a press would change: the note the AddNote tool
    // would place at a rest, or the note the RemoveNote tool would remove
    canvasElement.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        if (pointerId != null) return@addEventListener
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        when (model.toolState.now) {
            NoteEditorTool.AddNote -> model.place(placementAt(x, y))
            NoteEditorTool.RemoveNote -> model.hoverNote(noteCanvas()?.notePositionAt(x, y))
            null -> Unit
        }
    })
    canvasElement.addEventListener(PointerEvent.POINTER_LEAVE, {
        model.place(null)
        model.hoverNote(null)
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
            val tone = key.snapMidi(midi - noteCanvas.rowsOf(dy), config.pitchSnapState.now)
            if (tone != (model.toneState.now ?: midi)) tones.playNotes(listOf(tone))
            model.pitch(tone.takeIf { it != midi })
            return@addEventListener
        }
        val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
        val snapTicks = config.timeSnapState.now.beats.ticks
        val highest = phrase.restAfterOf(notePosition).ticks / snapTicks
        val lowest = if (isStretching) {
            val ticks = track()?.notes?.getOrNull(notePosition)?.beats?.ticks ?: return@addEventListener
            -((ticks - snapTicks).coerceAtLeast(0) / snapTicks)
        } else {
            -phrase.restBeforeOf(notePosition).ticks / snapTicks
        }
        val ticks = (noteCanvas.ticksOf(dx) / snapTicks).roundToInt().coerceIn(lowest, highest) * snapTicks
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
 * Renders a bar of a fixed height over the canvas, holding the play button, the note tools in the pigment of
 * [trackType], the measure buttons, which change the phrase [editor] edits, whose last measure is removable while it
 * is all rest, and the button that opens [listener] as the popover [listenerId].
 */
context(editor: NotationEditor, model: MelodyEditor)
private fun ViewScope.melodyToolbar(
    listenerId: Id,
    listener: NoteListener,
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    mod: Modifier,
) =
    row(modify(AlignItemsCenter, PaddingX(1), mod)) {
        playToggle(sourceState)
        noteTools(trackType)
        fun editMeasures(edit: Phrase.(Beats) -> Phrase) {
            val phrase = editor.notationState.now as? Phrase ?: return
            val measure = sourceState.now?.time?.measure ?: return
            editor.update(phrase.edit(measure))
        }
        val isRemovableState = editor.notationState.combine(sourceState) { notation, source ->
            val measure = source?.time?.measure
            measure != null && (notation as? Phrase)?.isLastMeasureEmpty(measure) == true
        }
        measureButtons(isRemovableState, { editMeasures { addMeasure(it) } }, { editMeasures { removeMeasure(it) } })
        button(null, modify(Attribute.AriaLabel.to("Listener"), BorderRadius1, Width(3), Height(3))) {
            icon(SvgFile.Microphone.small)
            setPopoverTarget(listenerId, true)
        }
        popover(listenerId, BorderRadius1) {
            context(listener) { noteListenerMenu() }
        }
    }

/**
 * Renders a bar of a fixed height describing the note of the music in [sourceState] that [model] selects, or while none
 * is, the phrase [editor] edits: its measures, against the most its sections hold, its key and its time.
 */
context(config: MusicConfig, editor: NotationEditor, model: MelodyEditor)
private fun ViewScope.melodyStatus(sourceState: Tap<MusicSource?>) = flowBlock(
    model.selectedNotePositionState.combine(sourceState) { notePosition, source ->
        notePosition?.let { source?.targetTrack?.notes?.getOrNull(it) }
    },
    // its place kept whether or not a note is shown, so the editor never changes height
    modify(FlexRow, AlignItemsCenter, PaddingX(1), Height100Pct, OverflowClip),
) { note ->
    val key = sourceState.now?.key ?: return@flowBlock
    val midi = note?.midi ?: run {
        notationStatus()
        return@flowBlock
    }
    val text = config.notationStyleState.tapOf { key.noteStatusText(midi, it) }
    textBlock(text.now, TextSmall).flowText(text, contentScope)
}

/** Shades the row of each of [keys] outside the scale of [source] through [noteCanvas], in ink at low strength. */
private fun HTMLCanvasElement.drawScaleLanes(noteCanvas: NoteCanvas, keys: IntRange, source: MusicSource) {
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
 * The keys a melody canvas draws for [track] of [source], from its lowest note to its highest, and at least the octave
 * up from the tonic near middle C, two octaves lower for a bass, with a key to spare on each side.
 */
private fun melodyKeysOf(source: MusicSource, track: TrackSource): IntRange {
    val octaves = if (track.melodyInstrument == MelodyInstrument.Bass) BASS_OCTAVES else 0
    val tonic = Interval(octaves * OCTAVE_KEYS).toMidi(source.key)
    val keys = track.notes.mapNotNull { it.midi } + listOf(tonic, tonic + OCTAVE_KEYS)
    return keys.min() - 1..keys.max() + 1
}

/** The notes of [track] of [source] as this canvas shows them through [window], a row for each of [keys], highest on top. */
private fun HTMLCanvasElement.melodyCanvasOf(
    source: MusicSource,
    track: TrackSource,
    window: TimeWindow,
    keys: IntRange = melodyKeysOf(source, track),
) = NoteCanvas(source, track, window, width, height, keys.count()) { event -> event.midi?.let { keys.last - it } }

private const val BAR_HEIGHT = 5
private const val OCTAVE_KEYS = 12
private const val BASS_OCTAVES = -2
private const val LANE_ALPHA = 0.05
