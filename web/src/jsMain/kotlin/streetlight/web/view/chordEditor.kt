package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.storeOf
import kampfire.model.tapOf
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.flowText
import koala.dom.layout.flowBlock
import koala.external.resizeFlow
import koala.modifier.*
import koala.page.Id
import kotlinx.coroutines.flow.merge
import kotlinx.css.px
import kotlinx.html.js.canvas
import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.NotationId
import streetlight.model.music.Progression
import streetlight.model.music.TrackType
import streetlight.model.music.addMeasure
import streetlight.model.music.addNote
import streetlight.model.music.rechordNote
import streetlight.model.music.removeNote
import streetlight.model.music.trimmedPickup
import streetlight.model.music.withPickupBeats
import streetlight.model.music.resizeNote
import streetlight.model.music.restAfterOf
import streetlight.model.music.restBeatsAt
import streetlight.model.music.restBeforeOf
import streetlight.model.music.restStartAt
import streetlight.model.music.shiftNote
import streetlight.model.music.toGuitarMidi
import streetlight.model.music.isLastMeasureEmpty
import streetlight.model.music.removeMeasure
import streetlight.model.music.text.ChordParser
import streetlight.model.music.text.TimeSnap
import streetlight.model.music.ui.ChordEvent
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.ChordEditor
import streetlight.web.model.ChordPlacement
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteEditorTool
import streetlight.web.model.TimeWindow
import streetlight.web.model.Timeline
import streetlight.web.model.TonePlayer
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
 * Renders the first track of the music in [sourceState] under [timeline], a lane for each chord of [model] and a pill
 * for each note on its chord's lane in the pigment of [trackType] through the timeline's window, with a mark at each
 * measure, over the strum its chords are played with and a status bar naming the chord [model] selects. The chord menu
 * of the notation [notationId] adds lanes.
 */
context(config: MusicConfig, editor: NotationEditor, model: ChordEditor)
fun ViewScope.chordEditor(
    notationId: NotationId,
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    timeline: Timeline,
) = column(modify(Zen, BorderRadius1, OverflowClip)) {
    val outlineMod = Outline(1.px, KoalaVar.Ink.opacity(.1))
    context(timeline) { timeline() }
    // layers kept through every edit and drawn again, so an edit never shows a blank canvas: the notation, over it the
    // notes sounding, which playback redraws alone, and over both the selection, which a drag redraws alone
    lateinit var lanesElement: HTMLElement
    lateinit var notesElement: HTMLCanvasElement
    lateinit var playbackElement: HTMLCanvasElement
    lateinit var selectionElement: HTMLCanvasElement
    column(modify(Gap0, VoidBg, BorderRadius1, OverflowClip, Border(2.px, KoalaVar.Ink.opacity(.05)))) {
        val menuId = Id("chord-menu-$notationId")
        chordToolbar(menuId, sourceState, trackType, modify(Height(5), CardBg, MoonShadow, outlineMod))
        lanesElement = div(modify(PositionRelative, ColorFg(trackType.pigment.color), TextSmall)) {
            val layerMod = modify(PositionAbsolute, Css.Top.of(0.px), Css.Left.of(0.px), Width100Pct, Height100Pct)
            notesElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
            playbackElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
            // every swipe is the canvas's, as a note drags both ways
            selectionElement = canvas { addModifiers(modify(layerMod, Css.TouchAction.of("none"))) }
                .unsafeCast<HTMLCanvasElement>()
        }
        // sized as it is built, so the editor never grows a frame later
        lanesElement.fitRows(model.lanesState.now.size)
        strumRow()
        flowBlock(model.toolState, modify(ZenBg, MoonShadow, Height(4), outlineMod)) { tool ->
            if (tool == NoteEditorTool.AddNote) addStatus(sourceState, trackType, timeline, notesElement, storeOf(TimeSnap.Sixteenth))
            else chordStatus(sourceState)
        }
    }
    wireChordDrag(selectionElement, sourceState, timeline, app.get<TonePlayer>())
    launchEffect("chordEditor > notes") {
        merge(
            notesElement.resizeFlow(),
            sourceState.flow,
            timeline.windowState.flow,
            model.lanesState.flow,
            config.notationStyleState.flow,
        ).collect {
            val lanes = model.lanesState.now
            lanesElement.fitRows(lanes.size)
            notesElement.sizeToPixels()
            val source = sourceState.now ?: return@collect
            val track = source.targetTrack ?: return@collect
            val noteCanvas = notesElement.chordCanvasOf(source, track, timeline.windowState.now, lanes)
            notesElement.drawMeasureMarks(noteCanvas, source)
            val parser = ChordParser(source.key)
            val style = config.notationStyleState.now
            notesElement.drawNotes(noteCanvas) { event ->
                (event as? ChordEvent)?.chord?.let { parser.writeChord(it, style) }
            }
        }
    }
    launchEffect("chordEditor > playback") {
        merge(
            playbackElement.resizeFlow(),
            sourceState.flow,
            timeline.windowState.flow,
            model.lanesState.flow,
            editor.playheadState.flow,
        ).collect {
            playbackElement.sizeToPixels()
            val source = sourceState.now ?: return@collect
            val track = source.targetTrack ?: return@collect
            val noteCanvas = playbackElement.chordCanvasOf(source, track, timeline.windowState.now, model.lanesState.now)
            playbackElement.drawSounding(noteCanvas, editor.playheadState.now)
        }
    }
    launchEffect("chordEditor > selection") {
        merge(
            selectionElement.resizeFlow(),
            sourceState.flow,
            timeline.windowState.flow,
            model.lanesState.flow,
            model.selectedNotePositionState.flow,
            model.shiftTicksState.flow,
            model.stretchTicksState.flow,
            model.chordState.flow,
            model.placementState.flow,
            model.hoveredNotePositionState.flow,
        ).collect {
            selectionElement.sizeToPixels()
            val source = sourceState.now ?: return@collect
            val track = source.targetTrack ?: return@collect
            val lanes = model.lanesState.now
            val noteCanvas = selectionElement.chordCanvasOf(source, track, timeline.windowState.now, lanes)
            selectionElement.drawSelection(
                noteCanvas = noteCanvas,
                selected = model.selectedNotePositionState.now,
                shiftTicks = model.shiftTicksState.now,
                stretchTicks = model.stretchTicksState.now,
                row = model.chordState.now?.let { lanes.rowOf(it) },
            )
            model.placementState.now?.let { placement ->
                val row = lanes.rowOf(placement.chord) ?: return@let
                selectionElement.drawPlacement(noteCanvas, noteCanvas.origin + placement.tick, placement.beats.ticks, row)
            }
            selectionElement.drawHovered(noteCanvas, model.hoveredNotePositionState.now)
        }
    }
}

/**
 * Listens on [canvasElement] for a press of a note of the music in [sourceState] through the window of [timeline]. A
 * press on the note [model] selects drags it once past a threshold, along the axis it leaves by: along time by
 * sixteenths from where it stands and within the rests beside it, or to the lane nearest the pointer. A press on its
 * anchor stretches it along time, no shorter than a sixteenth. A release applies the change through [editor]. A press
 * elsewhere selects the note pressed, or none. With a tool in hand, a press uses it instead, and a pointer passing shows
 * what it would change: the AddNote tool places a note of the lane under it at a rest, the RemoveNote tool removes the
 * note pressed. [tones] sounds each chord a press selects or places and each lane a drag reaches.
 */
context(editor: NotationEditor, model: ChordEditor)
private fun wireChordDrag(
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
        return canvasElement.chordCanvasOf(source, track, timeline.windowState.now, model.lanesState.now)
    }
    fun chordOf(notePosition: Int) = (track()?.notes?.getOrNull(notePosition) as? ChordEvent)?.chord
    fun sound(chord: Chord) {
        val source = sourceState.now ?: return
        val track = track() ?: return
        val instrument = track.synthInstrument ?: return
        val capo = (source.capo ?: 0) + (track.capo ?: 0)
        tones.playNotes(chord.toGuitarMidi(source.key).map { it + capo }, instrument)
    }

    // the note the AddNote tool would place over a rest at [x] and [y], on the lane there, centered on [x] but kept
    // within the rest, cut short only where the rest is shorter than it; none off a rest or a lane
    fun placementAt(x: Double, y: Double): ChordPlacement? {
        val source = sourceState.now ?: return null
        val progression = editor.notationState.now as? Progression ?: return null
        val noteCanvas = noteCanvas() ?: return null
        val lanes = model.lanesState.now
        val chord = lanes.getOrNull(lanes.lastIndex - noteCanvas.rowAt(y)) ?: return null
        // read over a measure of pickup, so a chord may be placed before the downbeat
        val padded = progression.withPickupBeats(source.meter.measure)
        val pad = padded.downbeat.ticks - progression.downbeat.ticks
        val pointerTick = noteCanvas.tickAt(x, SNAP_TICKS) + pad
        val restStart = padded.restStartAt(pointerTick) ?: return null
        val restEnd = pointerTick + padded.restBeatsAt(pointerTick).ticks
        val beats = model.addBeatsState.now?.ticks ?: source.meter.measure.ticks
        val centered = noteCanvas.tickAt(x - noteCanvas.lengthOf(beats) / 2, SNAP_TICKS) + pad
        val tick = centered.coerceAtMost(restEnd - beats).coerceAtLeast(restStart)
        return ChordPlacement(tick - pad, Beats(minOf(beats, restEnd - tick)), chord)
    }

    canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        if (model.toolState.now == NoteEditorTool.AddNote) {
            val placement = placementAt(x, y) ?: return@addEventListener
            val source = sourceState.now ?: return@addEventListener
            val progression = editor.notationState.now as? Progression ?: return@addEventListener
            val padded = progression.withPickupBeats(source.meter.measure)
            val tick = placement.tick + padded.downbeat.ticks - progression.downbeat.ticks
            editor.update(padded.addNote(tick, placement.beats, placement.chord).trimmedPickup())
            sound(placement.chord)
            model.place(null)
            return@addEventListener
        }
        if (model.toolState.now == NoteEditorTool.RemoveNote) {
            val notePosition = noteCanvas()?.notePositionAt(x, y) ?: return@addEventListener
            val progression = editor.notationState.now as? Progression ?: return@addEventListener
            editor.update(progression.removeNote(notePosition).trimmedPickup())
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
            pressed?.let { chordOf(it) }?.let { sound(it) }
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
            val own = chordOf(notePosition) ?: return@addEventListener
            val row = noteCanvas.rowOf(notePosition) ?: return@addEventListener
            val lanes = model.lanesState.now
            val reached = (row + noteCanvas.rowsOf(dy).roundToInt()).coerceIn(0, lanes.lastIndex)
            val chord = lanes[lanes.lastIndex - reached]
            if (chord != (model.chordState.now ?: own)) sound(chord)
            model.rechord(chord.takeIf { it != own })
            return@addEventListener
        }
        val progression = editor.notationState.now as? Progression ?: return@addEventListener
        val highest = progression.restAfterOf(notePosition).ticks / SNAP_TICKS
        val lowest = if (isStretching) {
            val ticks = track()?.notes?.getOrNull(notePosition)?.beats?.ticks ?: return@addEventListener
            -((ticks - SNAP_TICKS).coerceAtLeast(0) / SNAP_TICKS)
        } else {
            -progression.restBeforeOf(notePosition).ticks / SNAP_TICKS
        }
        val ticks = (noteCanvas.ticksOf(dx) / SNAP_TICKS).roundToInt().coerceIn(lowest, highest) * SNAP_TICKS
        if (isStretching) model.stretch(ticks) else model.shift(ticks)
    })

    fun release(event: PointerEvent, isApplied: Boolean) {
        if (event.pointerId != pointerId) return
        pointerId = null
        val shiftTicks = model.shiftTicksState.now
        val stretchTicks = model.stretchTicksState.now
        val chord = model.chordState.now
        val notePosition = model.selectedNotePositionState.now
        val note = notePosition?.let { track()?.notes?.getOrNull(it) }
        val progression = editor.notationState.now as? Progression
        if (isApplied && notePosition != null && note != null && progression != null) {
            if (shiftTicks != 0) editor.update(progression.shiftNote(notePosition, shiftTicks))
            if (stretchTicks != 0) editor.update(
                progression.resizeNote(notePosition, Beats(note.beats.ticks + stretchTicks))
            )
            if (chord != null) editor.update(progression.rechordNote(notePosition, chord))
        }
        model.clearDrag()
    }
    canvasElement.addEventListener(PointerEvent.POINTER_UP, { release(it, true) })
    canvasElement.addEventListener(PointerEvent.POINTER_CANCEL, { release(it, false) })
}

/**
 * Renders a bar of a fixed height over the canvas, holding the play button, the note tools in the pigment of
 * [trackType], the measure buttons, which change the progression [editor] edits, whose last measure is removable while
 * it is all rest, and the button that opens the chord menu as the popover [menuId].
 */
context(config: MusicConfig, editor: NotationEditor, model: ChordEditor)
private fun ViewScope.chordToolbar(menuId: Id, sourceState: Tap<MusicSource?>, trackType: TrackType, mod: Modifier) =
    row(modify(AlignItemsCenter, PaddingX(1), mod)) {
        playToggle(sourceState)
        noteTools(trackType)
        fun editMeasures(edit: Progression.(Beats) -> Progression) {
            val progression = editor.notationState.now as? Progression ?: return
            val measure = sourceState.now?.meter?.measure ?: return
            editor.update(progression.edit(measure))
        }
        val isRemovableState = editor.notationState.combine(sourceState) { notation, source ->
            val measure = source?.meter?.measure
            measure != null && (notation as? Progression)?.isLastMeasureEmpty(measure) == true
        }
        measureButtons(isRemovableState, { editMeasures { addMeasure(it) } }, { editMeasures { removeMeasure(it) } })
        button(null, modify(Attribute.AriaLabel.to("Chords"), BorderRadius1, Width(3), Height(3))) {
            icon(SvgFile.Chord.small)
            setPopoverTarget(menuId, true)
        }
        popover(menuId, BorderRadius1) {
            flowBlock(editor.sheetState.tapOf { it.music.key }) { key -> chordMenu(key) }
        }
    }

/**
 * Renders a bar of a fixed height naming the chord of the music in [sourceState] that [model] selects, or while none is,
 * the progression [editor] edits: its measures, against the most its sections hold, its key and its meter.
 */
context(config: MusicConfig, editor: NotationEditor, model: ChordEditor)
private fun ViewScope.chordStatus(sourceState: Tap<MusicSource?>) = flowBlock(
    model.selectedNotePositionState.combine(sourceState) { notePosition, source ->
        notePosition?.let { source?.targetTrack?.notes?.getOrNull(it) as? ChordEvent }?.chord
    },
    // its place kept whether or not a chord is shown, so the editor never changes height
    modify(FlexRow, AlignItemsCenter, PaddingX(1), Height100Pct, OverflowClip),
) { chord ->
    val key = sourceState.now?.key ?: return@flowBlock
    if (chord == null) {
        notationStatus()
        return@flowBlock
    }
    val text = config.notationStyleState.tapOf { ChordParser(key).writeChord(chord, it) }
    textBlock(text.now, TextSmall).flowText(text, contentScope)
}

/** The notes of [track] of [source] as this canvas shows them through [window], a row for each of [lanes], highest on top. */
private fun HTMLCanvasElement.chordCanvasOf(source: MusicSource, track: TrackSource, window: TimeWindow, lanes: List<Chord>) =
    NoteCanvas(source, track, window, width, height, lanes.size) { event ->
        (event as? ChordEvent)?.chord?.let { lanes.rowOf(it) }
    }

/** The row of the lane of [chord] among these lanes, lowest first, highest on top, `null` without one. */
private fun List<Chord>.rowOf(chord: Chord) = indexOf(chord).takeIf { it >= 0 }?.let { lastIndex - it }

private val SNAP_TICKS = TimeSnap.Sixteenth.beats.ticks
