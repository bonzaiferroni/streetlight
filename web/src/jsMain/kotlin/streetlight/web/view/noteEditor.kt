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
import kotlinx.html.js.canvas
import streetlight.model.music.Beats
import streetlight.model.music.TrackType
import streetlight.model.music.text.label
import streetlight.model.music.text.TimeSnap
import streetlight.model.music.text.measureFractionText
import streetlight.model.music.ui.MusicSource
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteEditor
import streetlight.web.model.NoteEditorTool
import streetlight.web.model.Timeline
import web.canvas.CanvasRenderingContext2D
import web.canvas.ID
import web.device.devicePixelRatio
import web.events.addEventListener
import web.html.HTMLButtonElement
import web.html.HTMLCanvasElement
import web.pointer.POINTER_CANCEL
import web.pointer.POINTER_DOWN
import web.pointer.POINTER_MOVE
import web.pointer.POINTER_UP
import web.pointer.PointerEvent
import kotlin.math.roundToInt

/**
 * Renders the button that plays the music in [sourceState] through [editor] from the note [model] selects, or from the
 * start without one, and stops it while it plays.
 */
context(editor: NotationEditor, model: NoteEditor)
internal fun ViewScope.playToggle(sourceState: Tap<MusicSource?>) =
    iconToggle("Play", editor.isPlayingState, SvgFile.PlayerStop.filled, SvgFile.PlayerPlay.filled, {
        val track = sourceState.now?.tracks?.firstOrNull()
        editor.play(model.selectedNotePositionState.now?.let { track?.notes?.getOrNull(it)?.tick })
    })

/** Renders the tools of [model] that add a note, drawn as one in the pigment of [trackType], and remove one. */
context(model: NoteEditor)
internal fun ViewScope.noteTools(trackType: TrackType) {
    iconToggle(
        "Add note",
        model.toolState.tapOf { it == NoteEditorTool.AddNote },
        SvgFile.Circle.filled,
        SvgFile.Circle.filled,
        { model.toggleTool(NoteEditorTool.AddNote) },
        toolButtonMod,
        modify(IconStyle.DefaultMod, ColorFg(trackType.pigment.color)),
        pressedMod = InkBg,
    )
    iconToggle(
        "Remove note",
        model.toolState.tapOf { it == NoteEditorTool.RemoveNote },
        SvgFile.Minus.small,
        SvgFile.Minus.small,
        { model.toggleTool(NoteEditorTool.RemoveNote) },
        toolButtonMod,
        pressedMod = InkBg,
    )
}

/**
 * Renders the buttons that [add] a measure at the end, dimmed and disabled while one more would not fit a section the
 * notation [editor] edits plays in, and [remove] the last, dimmed and disabled unless [isRemovableState].
 */
context(editor: NotationEditor)
internal fun ViewScope.measureButtons(isRemovableState: Tap<Boolean>, add: () -> Unit, remove: () -> Unit) {
    val addElement = button(add, modify(Attribute.AriaLabel.to("Add measure"), toolButtonMod)) {
        icon(SvgFile.MeasurePlus.small)
    }
    val removeElement = button(remove, modify(Attribute.AriaLabel.to("Remove measure"), toolButtonMod)) {
        icon(SvgFile.MeasureMinus.small)
    }
    fun HTMLButtonElement.showEnabled(isOn: Boolean) {
        disabled = !isOn
        if (isOn) unmodify(OpacityLow) else modify(OpacityLow)
    }
    addElement.showEnabled(editor.isMeasureAddableState.now)
    removeElement.showEnabled(isRemovableState.now)
    launchEffect("measureButtons > addable") {
        editor.isMeasureAddableState.flow.collect { addElement.showEnabled(it) }
    }
    launchEffect("measureButtons > removable") { isRemovableState.flow.collect { removeElement.showEnabled(it) } }
}

/** Renders the measures of the notation [editor] edits, against the most its sections hold, its key and its time. */
context(editor: NotationEditor)
internal fun ViewScope.notationStatus() = flowBlock(
    editor.sheetState,
    modify(FlexRow, AlignItemsCenter, Gap(2)),
) { sheet ->
    val measure = sheet.music.time.measure.ticks
    val measures = (editor.notationState.now.length.ticks + measure - 1) / measure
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
 * sets its length on the grid of [timeSnapState], up to the measure.
 */
context(model: NoteEditor)
internal fun ViewScope.addStatus(
    sourceState: Tap<MusicSource?>,
    trackType: TrackType,
    timeline: Timeline,
    notesElement: HTMLCanvasElement,
    timeSnapState: Tap<TimeSnap>,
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
        val snapTicks = timeSnapState.now.beats.ticks
        model.setAddBeats(Beats(((ticks / snapTicks).roundToInt() * snapTicks).coerceIn(snapTicks, measureTicks)))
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


private val toolButtonMod = modify(BorderRadius1, Width(3), Height(3))
private const val ADD_TRACK_UNITS = 16
