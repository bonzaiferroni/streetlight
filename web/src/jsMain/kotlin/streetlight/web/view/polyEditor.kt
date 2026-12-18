package streetlight.web.view

import kampfire.model.combine
import kampfire.model.Tap
import kampfire.model.tapOf
import koala.dom.component.*
import koala.dom.flowText
import koala.dom.layout.flowBlock
import koala.dom.ViewScope
import koala.external.resizeFlow
import koala.modifier.*
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.merge
import kotlinx.css.px
import kotlinx.html.js.canvas
import streetlight.model.music.addMeasure
import streetlight.model.music.addNote
import streetlight.model.music.Beats
import streetlight.model.music.gapOf
import streetlight.model.music.Interval
import streetlight.model.music.isLastMeasureEmpty
import streetlight.model.music.Passage
import streetlight.model.music.positionOf
import streetlight.model.music.removeMeasure
import streetlight.model.music.removeNote
import streetlight.model.music.repitchNote
import streetlight.model.music.resizeNote
import streetlight.model.music.shiftNote
import streetlight.model.music.shiftRangeOf
import streetlight.model.music.text.noteStatusText
import streetlight.model.music.text.snapMidi
import streetlight.model.music.TrackType
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteEditorTool
import streetlight.web.model.PolyEditor
import streetlight.web.model.PolyPlacement
import streetlight.web.model.Timeline
import streetlight.web.model.TimeWindow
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

/**
 * Renders the first track of the music in [sourceState] under [timeline], a pill for each note in the pigment of
 * [trackType] across the lane through the timeline's window, with a mark at each measure, over a status bar naming the
 * note [model] selects on a press, whose place and length [editor] changes.
 */
context(config: MusicConfig, editor: NotationEditor, model: PolyEditor)
fun ViewScope.polyEditor(
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    timeline: Timeline,
) =
    column(modify(Zen, BorderRadius1, OverflowClip)) {
        val outlineMod = Outline(1.px, KoalaVar.Ink.opacity(.1))
        context(timeline) { timeline() }
        // layers kept through every edit and drawn again, so an edit never shows a blank canvas: the notation, over it the
        // notes sounding, which playback redraws alone, and over both the selection, which a drag redraws alone
        lateinit var lanesElement: HTMLElement
        lateinit var notesElement: HTMLCanvasElement
        lateinit var playbackElement: HTMLCanvasElement
        lateinit var selectionElement: HTMLCanvasElement
        column(modify(Gap0, VoidBg, BorderRadius1, OverflowClip, Border(2.px, KoalaVar.Ink.opacity(.05) ))) {
            polyToolbar(sourceState, trackType, modify(Height(5), CardBg, MoonShadow, outlineMod))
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
                source.targetTrack?.let { lanesElement.fitRows(polyKeysOf(it).count()) }
            }
            flowBlock(model.toolState, modify(ZenBg, MoonShadow, Height(4), outlineMod)) { tool ->
                if (tool == NoteEditorTool.AddNote) addStatus(sourceState, trackType, timeline, notesElement, config.timeSnapState)
                else polyStatus(sourceState)
            }
        }
        wireNoteDrag(selectionElement, sourceState, timeline, app.get<TonePlayer>())
        launchEffect("polyEditor > notes") {
            merge(
                notesElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                config.notationStyleState.flow,
            ).collect {
                val source = sourceState.now
                val track = source?.targetTrack ?: return@collect notesElement.sizeToPixels()
                val keys = polyKeysOf(track)
                lanesElement.fitRows(keys.count())
                notesElement.sizeToPixels()
                val noteCanvas = notesElement.polyCanvasOf(source, track, timeline.windowState.now, keys)
                notesElement.drawScaleLanes(noteCanvas, keys, source)
                notesElement.drawMeasureMarks(noteCanvas, source)
                val style = config.notationStyleState.now
                notesElement.drawNotes(noteCanvas) { event -> event.midi?.let { source.key.noteStatusText(it, style) } }
            }
        }
        launchEffect("polyEditor > playback") {
            merge(
                playbackElement.resizeFlow(),
                sourceState.flow,
                timeline.windowState.flow,
                editor.playheadState.flow
            ).collect {
                playbackElement.sizeToPixels()
                val source = sourceState.now ?: return@collect
                val track = source.targetTrack ?: return@collect
                val noteCanvas = playbackElement.polyCanvasOf(source, track, timeline.windowState.now)
                playbackElement.drawSounding(noteCanvas, editor.playheadState.now)
            }
        }
        launchEffect("polyEditor > selection") {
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
                val keys = polyKeysOf(track)
                val noteCanvas = selectionElement.polyCanvasOf(source, track, timeline.windowState.now, keys)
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
                        placement.start.ticks,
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
 * press on the note [model] selects drags it once past a threshold, along the axis it leaves by: along time on the grid
 * from where it stands, up to the next note of its pitch, or to the tone of the key's scale nearest the pointer that is
 * free while it sounds. A press on its anchor stretches it along time, no shorter than the grid. A release applies the
 * change through [editor]. A press elsewhere selects the note pressed, or none. With a tool in hand, a press uses it
 * instead, and a pointer passing shows what it would change: the AddNote tool places a note where its pitch is free, the
 * RemoveNote tool removes the note pressed. [tones] sounds each note a press selects or places and each tone a drag
 * reaches.
 */
context(config: MusicConfig, editor: NotationEditor, model: PolyEditor)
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
    fun passage() = editor.notationState.now as? Passage
    fun noteCanvas(): NoteCanvas? {
        val source = sourceState.now ?: return null
        val track = source.targetTrack ?: return null
        return canvasElement.polyCanvasOf(source, track, timeline.windowState.now)
    }
    fun sound(midi: Int) {
        val source = sourceState.now ?: return
        val track = source.targetTrack ?: return
        val instrument = track.synthInstrument ?: return
        tones.playNotes(listOf(midi + (source.capo ?: 0) + (track.capo ?: 0)), instrument)
    }

    // the note the AddNote tool would place at [x] and [y], centered on [x] but kept within the gap its pitch leaves
    // there, cut short only where the gap is shorter than it; none over a note of its pitch
    fun placementAt(x: Double, y: Double): PolyPlacement? {
        val source = sourceState.now ?: return null
        val track = source.targetTrack ?: return null
        val measure = source.meter.measure
        val keys = polyKeysOf(track)
        val noteCanvas = canvasElement.polyCanvasOf(source, track, timeline.windowState.now, keys)
        val snapTicks = config.timeSnapState.now.beats.ticks
        val midi = source.key.snapMidi((keys.last - noteCanvas.rowAt(y)).toDouble(), config.pitchSnapState.now)
        val pointerTick = noteCanvas.tickAt(x, snapTicks)
        val gap = passage()?.gapOf(Beats(pointerTick), Interval.ofMidi(midi, source.key), measure) ?: return null
        val beats = model.addBeatsState.now ?: measure
        val centered = noteCanvas.tickAt(x - noteCanvas.lengthOf(beats.ticks) / 2, snapTicks)
        // the first place on the grid within the gap, as the gap may open off it
        val earliest = -(-gap.start.ticks).floorDiv(snapTicks) * snapTicks
        val start = Beats(centered.coerceAtMost((gap.endInclusive - beats).ticks).coerceAtLeast(earliest))
        return PolyPlacement(start, minOf(beats, gap.endInclusive - start), midi)
    }

    canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        if (model.toolState.now == NoteEditorTool.AddNote) {
            val placement = placementAt(x, y) ?: return@addEventListener
            val source = sourceState.now ?: return@addEventListener
            val passage = passage() ?: return@addEventListener
            val interval = Interval.ofMidi(placement.midi, source.key)
            editor.update(passage.addNote(placement.start, placement.beats, interval, source.meter.measure))
            sound(placement.midi)
            model.place(null)
            return@addEventListener
        }
        if (model.toolState.now == NoteEditorTool.RemoveNote) {
            val notePosition = noteCanvas()?.notePositionAt(x, y) ?: return@addEventListener
            val passage = passage() ?: return@addEventListener
            editor.update(passage.removeNote(notePosition))
            model.hoverNote(null)
            return@addEventListener
        }
        if (model.toolState.now != null) return@addEventListener
        val noteCanvas = noteCanvas() ?: return@addEventListener
        val selected = model.selectedNotePositionState.now
        // the selected pill first, so its anchor's reach never takes a short note's drag, then the anchor, which sits
        // over the next note's start when no gap parts them
        val isOnSelected = selected != null && noteCanvas.isNoteAt(x, y, selected)
        val isAnchor = !isOnSelected && selected != null && noteCanvas.isAnchorAt(x, y, selected)
        if (!isOnSelected && !isAnchor) {
            val pressed = noteCanvas.notePositionAt(x, y)
            pressed?.let { noteCanvas.notes.getOrNull(it)?.midi }?.let { sound(it) }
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
    // would place, or the note the RemoveNote tool would remove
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
        val source = sourceState.now ?: return@addEventListener
        val noteCanvas = noteCanvas() ?: return@addEventListener
        val passage = passage() ?: return@addEventListener
        val note = passage.notes.getOrNull(notePosition) ?: return@addEventListener
        if (vertical) {
            val midi = note.interval.toMidi(source.key)
            val tone = source.key.snapMidi(midi - noteCanvas.rowsOf(dy), config.pitchSnapState.now)
            // over a tone taken while the note sounds, it stays on the last one free
            val isFree = tone == midi || passage.repitchNote(notePosition, Interval.ofMidi(tone, source.key)) != passage
            if (!isFree) return@addEventListener
            if (tone != (model.toneState.now ?: midi)) sound(tone)
            model.pitch(tone.takeIf { it != midi })
            return@addEventListener
        }
        val snapTicks = config.timeSnapState.now.beats.ticks
        val steps = (noteCanvas.ticksOf(dx) / snapTicks).roundToInt()
        if (isStretching) {
            val shortest = -((note.beats.ticks - snapTicks).coerceAtLeast(0) / snapTicks)
            val beats = note.beats + Beats(steps.coerceAtLeast(shortest) * snapTicks)
            val stretched = passage.resizeNote(notePosition, beats).notes[notePosition].beats
            model.stretch((stretched - note.beats).ticks)
        } else {
            val range = passage.shiftRangeOf(notePosition, source.meter.measure)
            model.shift(steps.coerceIn(range.first / snapTicks, range.last / snapTicks) * snapTicks)
        }
    })

    // applies what the drag shows, then selects the note again, as a change of its start or pitch may change its position
    fun applyDrag() {
        val source = sourceState.now ?: return
        val notePosition = model.selectedNotePositionState.now ?: return
        val passage = passage() ?: return
        val note = passage.notes.getOrNull(notePosition) ?: return
        val shiftTicks = model.shiftTicksState.now
        val stretchTicks = model.stretchTicksState.now
        val interval = model.toneState.now?.let { Interval.ofMidi(it, source.key) } ?: note.interval
        val edited = when {
            shiftTicks != 0 -> passage.shiftNote(notePosition, shiftTicks, source.meter.measure)
            stretchTicks != 0 -> passage.resizeNote(notePosition, note.beats + Beats(stretchTicks))
            interval != note.interval -> passage.repitchNote(notePosition, interval)
            else -> return
        }
        editor.update(edited)
        model.select(edited.positionOf(note.start + Beats(shiftTicks), interval))
    }

    fun release(event: PointerEvent, isApplied: Boolean) {
        if (event.pointerId != pointerId) return
        pointerId = null
        if (isApplied) applyDrag()
        model.clearDrag()
    }
    canvasElement.addEventListener(PointerEvent.POINTER_UP, { release(it, true) })
    canvasElement.addEventListener(PointerEvent.POINTER_CANCEL, { release(it, false) })
}

/**
 * Renders a bar of a fixed height over the canvas, holding the play button, the note tools in the pigment of
 * [trackType], and the measure buttons, which change the passage [editor] edits, whose last measure is removable while
 * no note sounds in it.
 */
context(editor: NotationEditor, model: PolyEditor)
private fun ViewScope.polyToolbar(sourceState: Tap<MusicSource?>, trackType: TrackType, mod: Modifier) =
    row(modify(AlignItemsCenter, PaddingX(1), mod)) {
        playToggle(sourceState)
        noteTools(trackType)
        fun editMeasures(edit: Passage.(Beats) -> Passage) {
            val passage = editor.notationState.now as? Passage ?: return
            val measure = sourceState.now?.meter?.measure ?: return
            editor.update(passage.edit(measure))
        }
        val isRemovableState = editor.notationState.combine(sourceState) { notation, source ->
            val measure = source?.meter?.measure
            measure != null && (notation as? Passage)?.isLastMeasureEmpty(measure) == true
        }
        measureButtons(isRemovableState, { editMeasures { addMeasure(it) } }, { editMeasures { removeMeasure(it) } })
    }

/**
 * Renders a bar of a fixed height describing the note of the music in [sourceState] that [model] selects, or while none
 * is, the passage [editor] edits: its measures, against the most its sections hold, its key and its meter.
 */
context(config: MusicConfig, editor: NotationEditor, model: PolyEditor)
private fun ViewScope.polyStatus(sourceState: Tap<MusicSource?>) = flowBlock(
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

/** The keys a poly canvas draws for [track]: those its notes reach and at least C3 to C5, with a key to spare on each side. */
private fun polyKeysOf(track: TrackSource): IntRange {
    val keys = track.notes.mapNotNull { it.midi } + listOf(LOW_KEY, HIGH_KEY)
    return keys.min() - 1..keys.max() + 1
}

/**
 * The notes of [track] of [source] as this canvas shows them through [window], a row for each of [keys], highest on top,
 * and its ticks counted from the first downbeat, as a passage counts its own.
 */
private fun HTMLCanvasElement.polyCanvasOf(
    source: MusicSource,
    track: TrackSource,
    window: TimeWindow,
    keys: IntRange = polyKeysOf(track),
) = NoteCanvas(source, track, window, width, height, keys.count(), origin = 0) { event -> event.midi?.let { keys.last - it } }

private const val LOW_KEY = 48
private const val HIGH_KEY = 72
