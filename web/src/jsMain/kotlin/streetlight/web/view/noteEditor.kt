package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.tapOf
import koala.SvgFile
import koala.component.IconStyle
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.flowText
import koala.dom.layout.flowBlock
import koala.external.resizeFlow
import koala.modifier.*
import kotlinx.coroutines.flow.merge
import kotlinx.css.Color
import kotlinx.css.px
import kotlinx.html.js.canvas
import streetlight.model.music.Beats
import streetlight.model.music.Interval
import streetlight.model.music.MelodyType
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
import streetlight.model.music.repitchNote
import streetlight.model.music.shiftNote
import streetlight.model.music.TrackType
import streetlight.model.music.resizeNote
import streetlight.model.music.text.isInScale
import streetlight.model.music.text.label
import streetlight.model.music.text.measureFractionText
import streetlight.model.music.text.noteStatusText
import streetlight.model.music.text.scaleMidiNear
import streetlight.model.music.ui.MeasureMark
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.measureMarkOf
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.MelodyEditor
import streetlight.web.model.NoteEditorTool
import streetlight.web.model.MelodyPlacement
import streetlight.web.model.TimeWindow
import streetlight.web.model.TonePlayer
import streetlight.web.model.Timeline
import streetlight.web.model.leadSecondsOf
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.cssom.getComputedStyle
import web.device.devicePixelRatio
import web.events.addEventListener
import web.html.HTMLButtonElement
import web.html.HTMLCanvasElement
import web.pointer.POINTER_CANCEL
import web.pointer.POINTER_DOWN
import web.pointer.POINTER_LEAVE
import web.pointer.POINTER_MOVE
import web.pointer.POINTER_UP
import web.pointer.PointerEvent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Renders the first track of the music in [sourceState] under [timeline], a pill for each note in the pigment of
 * [trackType] across the lane through the timeline's window, with a mark at each measure, over a status bar naming the
 * note [model] selects on a press, whose place and length [editor] changes.
 */
context(config: MusicConfig, editor: NotationEditor, model: MelodyEditor)
fun ViewScope.noteEditor(sourceState: Tap<MusicSource?>, trackType: TrackType, timeline: Timeline) =
    column(modify(Zen, BorderRadius1, OverflowClip)) {
        val outlineMod = Outline(1.px, KoalaVar.Ink.opacity(.1))
        context(timeline) { timeline() }
        // layers kept through every edit and drawn again, so an edit never shows a blank canvas: the notation, over it the
        // notes sounding, which playback redraws alone, and over both the selection, which a drag redraws alone
        lateinit var notesElement: HTMLCanvasElement
        lateinit var playbackElement: HTMLCanvasElement
        lateinit var selectionElement: HTMLCanvasElement
        column(modify(Gap0, VoidBg, BorderRadius1, OverflowClip, Border(2.px, KoalaVar.Ink.opacity(.05) ))) {
            noteToolbar(sourceState, trackType, modify(Height(5), CardBg, MoonShadow, outlineMod))
            div(modify(PositionRelative, ColorFg(trackType.pigment.color), Height(CANVAS_HEIGHT))) {
                val layerMod = modify(PositionAbsolute, Css.Top.of(0.px), Css.Left.of(0.px), Width100Pct, Height100Pct)
                notesElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
                playbackElement = canvas { addModifiers(layerMod) }.unsafeCast<HTMLCanvasElement>()
                // every swipe is the canvas's, as a note drags both ways
                selectionElement = canvas { addModifiers(modify(layerMod, Css.TouchAction.of("none"))) }
                    .unsafeCast<HTMLCanvasElement>()
            }
            flowBlock(model.toolState, modify(ZenBg, MoonShadow, Height(4), outlineMod)) { tool ->
                if (tool == NoteEditorTool.AddNote) addStatus(sourceState, trackType, timeline, notesElement)
                else noteStatus(sourceState)
            }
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
                model.placementState.flow,
                model.hoveredNotePositionState.flow,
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
                selectionElement.drawPlacement(source, track, timeline.windowState.now, model.placementState.now)
                val hovered = model.hoveredNotePositionState.now
                selectionElement.drawHovered(source, track, timeline.windowState.now, hovered)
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
context(editor: NotationEditor, model: MelodyEditor)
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

    // the note the AddNote tool would place over a rest at [x] and [y], centered on [x] but kept within the rest, cut
    // short only where the rest is shorter than it; none off a rest
    fun placementAt(x: Double, y: Double): MelodyPlacement? {
        val source = sourceState.now ?: return null
        val phrase = editor.notationState.now as? Phrase ?: return null
        val noteCanvas = noteCanvas() ?: return null
        val pointerTick = noteCanvas.tickAt(x)
        val restStart = phrase.restStartAt(pointerTick) ?: return null
        val restEnd = pointerTick + phrase.restBeatsAt(pointerTick).ticks
        val beats = model.addBeatsState.now?.ticks ?: source.time.measure.ticks
        val centered = noteCanvas.tickAt(x - noteCanvas.lengthOf(beats) / 2)
        val tick = centered.coerceAtMost(restEnd - beats).coerceAtLeast(restStart)
        val midi = source.key.scaleMidiNear(noteCanvas.keyAt(y).toDouble())
        return MelodyPlacement(tick, Beats(minOf(beats, restEnd - tick)), midi)
    }

    canvasElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        val x = event.offsetX * devicePixelRatio
        val y = event.offsetY * devicePixelRatio
        if (model.toolState.now == NoteEditorTool.AddNote) {
            val placement = placementAt(x, y) ?: return@addEventListener
            val key = sourceState.now?.key ?: return@addEventListener
            val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
            editor.update(phrase.addNote(placement.tick, placement.beats, Interval.ofMidi(placement.midi, key)))
            tones.playNotes(listOf(placement.midi))
            model.place(null)
            return@addEventListener
        }
        if (model.toolState.now == NoteEditorTool.RemoveNote) {
            val notePosition = noteCanvas()?.notePositionAt(x, y) ?: return@addEventListener
            val phrase = editor.notationState.now as? Phrase ?: return@addEventListener
            editor.update(phrase.removeNote(notePosition))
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
 * [editor] from the note [model] selects, or from the start without one, and stops it while it plays, the tools that
 * add a note, drawn as one in the pigment of [trackType], and remove one, and the buttons that add a measure at the
 * end, dimmed and disabled while one more would not fit a section the phrase plays in, and remove the last, dimmed
 * and disabled while it holds a note.
 */
context(editor: NotationEditor, model: MelodyEditor)
private fun ViewScope.noteToolbar(
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    mod: Modifier,
) =
    row(modify(AlignItemsCenter, PaddingX(1), mod)) {
        iconToggle("Play", editor.isPlayingState, SvgFile.PlayerStop.filled, SvgFile.PlayerPlay.filled, {
            val track = sourceState.now?.tracks?.firstOrNull()
            editor.play(model.selectedNotePositionState.now?.let { track?.notes?.getOrNull(it)?.tick })
        })
        iconToggle(
            "Add note",
            model.toolState.tapOf { it == NoteEditorTool.AddNote },
            SvgFile.Circle.filled,
            SvgFile.Circle.filled,
            { model.toggleTool(NoteEditorTool.AddNote) },
            modify(BorderRadius1, Width(3), Height(3)),
            modify(IconStyle.DefaultMod, ColorFg(trackType.pigment.color)),
            pressedMod = InkBg,
        )
        iconToggle(
            "Remove note",
            model.toolState.tapOf { it == NoteEditorTool.RemoveNote },
            SvgFile.Minus.small,
            SvgFile.Minus.small,
            { model.toggleTool(NoteEditorTool.RemoveNote) },
            modify(BorderRadius1, Width(3), Height(3)),
            pressedMod = InkBg,
        )
        fun editMeasures(edit: Phrase.(Beats) -> Phrase) {
            val phrase = editor.notationState.now as? Phrase ?: return
            val measure = sourceState.now?.time?.measure ?: return
            editor.update(phrase.edit(measure))
        }
        val buttonMod = modify(BorderRadius1, Width(3), Height(3))
        val addElement = button(
            { editMeasures { addMeasure(it) } },
            modify(Attribute.AriaLabel.to("Add measure"), buttonMod),
        ) {
            icon(SvgFile.MeasurePlus.small)
        }
        val removeElement = button(
            { editMeasures { removeMeasure(it) } },
            modify(Attribute.AriaLabel.to("Remove measure"), buttonMod),
        ) {
            icon(SvgFile.MeasureMinus.small)
        }
        val isRemovable = editor.notationState.combine(sourceState) { notation, source ->
            val measure = source?.time?.measure
            measure != null && (notation as? Phrase)?.isLastMeasureEmpty(measure) == true
        }
        fun HTMLButtonElement.showEnabled(isOn: Boolean) {
            disabled = !isOn
            if (isOn) unmodify(OpacityLow) else modify(OpacityLow)
        }
        addElement.showEnabled(editor.isMeasureAddableState.now)
        removeElement.showEnabled(isRemovable.now)
        launchEffect("noteToolbar > addable") {
            editor.isMeasureAddableState.flow.collect { addElement.showEnabled(it) }
        }
        launchEffect("noteToolbar > removable") { isRemovable.flow.collect { removeElement.showEnabled(it) } }
    }

/**
 * Renders a bar of a fixed height describing the note of the music in [sourceState] that [model] selects, or while none
 * is, the phrase [editor] edits: its measures, against the most its sections hold, its key and its time.
 */
context(config: MusicConfig, editor: NotationEditor, model: MelodyEditor)
private fun ViewScope.noteStatus(sourceState: Tap<MusicSource?>) = flowBlock(
    model.selectedNotePositionState.combine(sourceState) { notePosition, source ->
        notePosition?.let { source?.tracks?.firstOrNull()?.notes?.getOrNull(it) }
    },
    // its place kept whether or not a note is shown, so the editor never changes height
    modify(FlexRow, AlignItemsCenter, PaddingX(1), Height100Pct, OverflowClip),
) { note ->
    val key = sourceState.now?.key ?: return@flowBlock
    val midi = note?.midi ?: run {
        phraseStatus()
        return@flowBlock
    }
    val text = config.notationStyleState.tapOf { key.noteStatusText(midi, it) }
    textBlock(text.now, TextSmall).flowText(text, contentScope)
}

/** Renders the measures of the phrase [editor] edits, against the most its sections hold, its key and its time. */
context(editor: NotationEditor)
private fun ViewScope.phraseStatus() = flowBlock(
    editor.sheetState,
    modify(FlexRow, AlignItemsCenter, Gap(2)),
) { sheet ->
    val phrase = editor.notationState.now as? Phrase ?: return@flowBlock
    val measure = sheet.music.time.measure.ticks
    val measures = (phrase.length.ticks + measure - 1) / measure
    val max = editor.maxLengthState.now?.let { it.ticks / measure }
    statusPair("Measures", if (max != null) "$measures of $max" else "$measures")
    statusPair("Key", sheet.music.key.label)
    statusPair("Time", "${sheet.music.time.beats}/${sheet.music.time.beatUnit}")
}

/** Renders [label] muted, then [value] in full ink. */
private fun ViewScope.statusPair(label: String, value: String) = row(modify(AlignItemsCenter, Gap(1))) {
    textBlock(label, modify(TextSmall, InkDimFg))
    textBlock(value, TextSmall)
}

/**
 * Renders a bar of a fixed height holding the note the AddNote tool of [model] places, in the pigment of [trackType]
 * over a track a measure long, at the scale [notesElement] draws the music in [sourceState] through the window of
 * [timeline], up to [ADD_TRACK_UNITS] wide, then its length as a fraction of the measure. A press or drag on the track
 * sets its length by sixteenths, up to the measure.
 */
context(model: MelodyEditor)
private fun ViewScope.addStatus(
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    timeline: Timeline,
    notesElement: HTMLCanvasElement,
) = row(modify(AlignItemsCenter, PaddingX(1), Height100Pct)) {
    val trackElement = canvas {
        addModifiers(
            modify(MaxWidth(ADD_TRACK_UNITS), Height(2), ColorFg(trackType.pigment.color), Css.TouchAction.of("none"))
        )
    }.unsafeCast<HTMLCanvasElement>()
    val text = model.addBeatsState.combine(sourceState) { beats, source ->
        source?.time?.measure?.let { (beats ?: it).measureFractionText(it) }.orEmpty()
    }
    textBlock(text.now, modify(TextSmall, MarginLeft(1))).flowText(text, contentScope)

    // the track spans a measure at the canvas's scale, up to its widest, so the text sits just past it
    fun draw() {
        val source = sourceState.now ?: return trackElement.sizeToPixels()
        val measureTicks = source.time.measure.ticks
        val pixelsPerSecond = notesElement.getBoundingClientRect().width / timeline.windowState.now.spanSeconds
        trackElement.style.setProperty("width", "${measureTicks * source.secondsPerTick * pixelsPerSecond}px")
        trackElement.sizeToPixels()
        val context = trackElement.getContext(CanvasRenderingContext2D.ID) ?: return
        val measure = trackElement.width.toDouble()
        val length = measure * (model.addBeatsState.now?.ticks ?: measureTicks) / measureTicks
        val height = trackElement.height.toDouble()
        context.fillStyle = trackElement.readColor()
        context.globalAlpha = DisplayStyle.LowOpacity
        context.drawNote(0.0, 0.0, measure, height)
        context.fill()
        context.globalAlpha = 1.0
        context.drawNote(0.0, 0.0, length, height)
        context.fill()
    }

    var pointerId: Int? = null
    fun setLength(event: PointerEvent) {
        val source = sourceState.now ?: return
        val measureTicks = source.time.measure.ticks
        val ticks = event.offsetX * devicePixelRatio / trackElement.width * measureTicks
        model.setAddBeats(Beats(((ticks / SNAP_TICKS).roundToInt() * SNAP_TICKS).coerceIn(SNAP_TICKS, measureTicks)))
    }
    trackElement.addEventListener(PointerEvent.POINTER_DOWN, { event ->
        trackElement.setPointerCapture(event.pointerId)
        pointerId = event.pointerId
        setLength(event)
    })
    trackElement.addEventListener(PointerEvent.POINTER_MOVE, { event ->
        if (event.pointerId == pointerId) setLength(event)
    })
    trackElement.addEventListener(PointerEvent.POINTER_UP, { pointerId = null })
    trackElement.addEventListener(PointerEvent.POINTER_CANCEL, { pointerId = null })

    launchEffect("addStatus") {
        merge(
            trackElement.resizeFlow(),
            notesElement.resizeFlow(),
            sourceState.flow,
            timeline.windowState.flow,
            model.addBeatsState.flow,
        ).collect { draw() }
    }
}

/**
 * Draws each note of [track] of [source] as a pill on its key, over the marks of its measures in the system color mixed
 * toward the void, each as tall and wide as its weight in the measure, over a darker lane for each key outside the
 * scale, through [window].
 */
private fun HTMLCanvasElement.drawNotes(source: MusicSource, track: TrackSource, window: TimeWindow) {
    sizeToPixels()
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--ink").trim()})"
    context.globalAlpha = LANE_ALPHA
    // a darker lane for each key outside the scale
    for (key in noteCanvas.lanes) {
        if (source.key.isInScale(key)) continue
        context.fillRect(0.0, noteCanvas.topOf(key), width.toDouble(), noteCanvas.keyHeight)
    }

    // the system color mixed toward the canvas's ground rather than see-through, so a mark never shows a lane through it
    context.fillStyle = readColorOf(ColorMix(KoalaVar.SystemFg, MEASURE_MARK_PERCENT, KoalaVar.VoidBg))
    context.globalAlpha = 1.0
    // each pulse from the first downbeat to the end, its mark as tall and wide as its weight in the measure, centered
    // on its tick across the middle
    for (tick in 0..source.measureTickOf(source.measureCount + 1) step source.time.pulse.ticks) {
        val mark = measureMarkOf(tick, source.time) ?: continue
        val markHeight = height * when (mark) {
            MeasureMark.Bar -> 1.0
            MeasureMark.Half -> HALF_MARK_SHARE
            MeasureMark.Pulse -> PULSE_MARK_SHARE
        }
        val markWidth = devicePixelRatio * when (mark) {
            MeasureMark.Bar -> BAR_MARK_PIXELS
            MeasureMark.Half -> HALF_MARK_PIXELS
            MeasureMark.Pulse -> PULSE_MARK_PIXELS
        }
        context.fillRect(noteCanvas.xOf(tick) - markWidth / 2, (height - markHeight) / 2, markWidth, markHeight)
    }

    context.fillStyle = readColor()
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
 * Draws the note [placement] would place among [track] of [source] through [window], over what is drawn already: a pill
 * in the canvas's color at half strength. Draws nothing without [placement].
 */
private fun HTMLCanvasElement.drawPlacement(
    source: MusicSource,
    track: TrackSource,
    window: TimeWindow,
    placement: MelodyPlacement?,
) {
    placement ?: return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    context.fillStyle = readColor()
    context.globalAlpha = SELECTED_ALPHA
    context.drawNote(
        noteCanvas.xOf(noteCanvas.origin + placement.tick),
        noteCanvas.topOf(placement.midi),
        noteCanvas.lengthOf(placement.beats.ticks),
        noteCanvas.keyHeight
    )
    context.fill()
    context.globalAlpha = 1.0
}

/**
 * Draws the note of [track] of [source] at the note position [hovered] through [window], over where [drawNotes] draws
 * it: a pill in red, the note a press would remove. Draws nothing without [hovered].
 */
private fun HTMLCanvasElement.drawHovered(source: MusicSource, track: TrackSource, window: TimeWindow, hovered: Int?) {
    val note = hovered?.let { track.notes.getOrNull(it) } ?: return
    val key = note.midi ?: return
    val context = getContext(CanvasRenderingContext2D.ID) ?: return
    val noteCanvas = NoteCanvas(source, track, window, width, height)
    context.fillStyle = "rgb(${getComputedStyle(this).getPropertyValue("--red").trim()})"
    context.drawNote(
        noteCanvas.xOf(note.tick),
        noteCanvas.topOf(key),
        noteCanvas.lengthOf(note.beats.ticks),
        noteCanvas.keyHeight
    )
    context.fill()
}

/**
 * The notes of [track] of [source] as a canvas [width] by [height] pixels shows them through [window], from its lowest
 * note to its highest, and at least the octave up from the tonic near middle C, two octaves lower for a bass, with a
 * key to spare on each side, shared by what draws them and what finds one under a pointer.
 */
private class NoteCanvas(
    private val source: MusicSource,
    private val track: TrackSource,
    private val window: TimeWindow,
    width: Int,
    height: Int,
) {
    private val notes = track.notes
    private val keys = run {
        val octaves = if (track.melodyType == MelodyType.Bass) BASS_OCTAVES else 0
        val tonic = Interval(octaves * OCTAVE_KEYS).toMidi(source.key)
        notes.mapNotNull { it.midi } + listOf(tonic, tonic + OCTAVE_KEYS)
    }
    private val highKey = keys.max() + 1
    // every key drawn, from the spare below the lowest to the spare above the highest
    val lanes = keys.min() - 1..highKey
    val keyHeight = height.toDouble() / (highKey - keys.min() + 2)
    // the first event's tick, where a phrase's ticks count from
    val origin = track.events.firstOrNull()?.tick ?: 0
    private val leadSeconds = leadSecondsOf(source)
    private val pixelsPerSecond = width / window.spanSeconds

    fun xOf(tick: Int) = (leadSeconds + tick * source.secondsPerTick - window.startSeconds) * pixelsPerSecond
    fun lengthOf(ticks: Int) = ticks * source.secondsPerTick * pixelsPerSecond
    fun ticksOf(pixels: Double) = pixels / pixelsPerSecond / source.secondsPerTick
    fun keysOf(pixels: Double) = pixels / keyHeight
    fun topOf(key: Int) = (highKey - key) * keyHeight
    fun middleOf(key: Int) = topOf(key) + keyHeight / 2

    /** The tick of the phrase at [x], on the snap grid at or before it. */
    fun tickAt(x: Double): Int {
        val tick = (x / pixelsPerSecond + window.startSeconds - leadSeconds) / source.secondsPerTick - origin
        return floor(tick / SNAP_TICKS).toInt() * SNAP_TICKS
    }

    /** The key at [y]. */
    fun keyAt(y: Double) = highKey - floor(y / keyHeight).toInt()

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

/** The color [color] takes on this canvas, read through its text color so a mix of other colors arrives resolved. */
private fun HTMLCanvasElement.readColorOf(color: Color): String {
    val before = style.color
    style.color = color.toString()
    val resolved = readColor()
    style.color = before
    return resolved
}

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
private const val OCTAVE_KEYS = 12
private const val BASS_OCTAVES = -2
private const val ADD_TRACK_UNITS = 16
private const val BAR_MARK_PIXELS = 4.0
private const val HALF_MARK_PIXELS = 2.0
private const val PULSE_MARK_PIXELS = 1.0
private const val MEASURE_MARK_PERCENT = 25
private const val LANE_ALPHA = 0.05
private const val HALF_MARK_SHARE = 0.25
private const val PULSE_MARK_SHARE = 0.125
