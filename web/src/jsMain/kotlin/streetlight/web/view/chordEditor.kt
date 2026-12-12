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
import streetlight.model.music.isLastMeasureEmpty
import streetlight.model.music.removeMeasure
import streetlight.model.music.text.ChordParser
import streetlight.model.music.ui.ChordEvent
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.TrackSource
import streetlight.web.model.ChordEditor
import streetlight.web.model.MusicConfig
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteEditorTool
import streetlight.web.model.TimeWindow
import streetlight.web.model.Timeline
import web.html.HTMLCanvasElement

/**
 * Renders the first track of the music in [sourceState] under [timeline], a lane for each chord of [model] and a pill
 * for each note on its chord's lane in the pigment of [trackType] through the timeline's window, with a mark at each
 * measure, over a status bar naming the chord [model] selects. The chord menu of the notation [notationId] adds lanes.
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
    lateinit var notesElement: HTMLCanvasElement
    lateinit var playbackElement: HTMLCanvasElement
    lateinit var selectionElement: HTMLCanvasElement
    column(modify(Gap0, VoidBg, BorderRadius1, OverflowClip, Border(2.px, KoalaVar.Ink.opacity(.05)))) {
        val menuId = Id("chord-menu-$notationId")
        chordToolbar(menuId, sourceState, trackType, modify(Height(5), CardBg, MoonShadow, outlineMod))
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
            else chordStatus(sourceState)
        }
    }
    launchEffect("chordEditor > notes") {
        merge(
            notesElement.resizeFlow(),
            sourceState.flow,
            timeline.windowState.flow,
            model.lanesState.flow,
        ).collect {
            notesElement.sizeToPixels()
            val source = sourceState.now ?: return@collect
            val track = source.tracks.firstOrNull() ?: return@collect
            val noteCanvas = notesElement.chordCanvasOf(source, track, timeline.windowState.now, model.lanesState.now)
            notesElement.drawMeasureMarks(noteCanvas, source)
            notesElement.drawNotes(noteCanvas)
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
            val track = source.tracks.firstOrNull() ?: return@collect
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
            val track = source.tracks.firstOrNull() ?: return@collect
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
            val measure = sourceState.now?.time?.measure ?: return
            editor.update(progression.edit(measure))
        }
        val isRemovableState = editor.notationState.combine(sourceState) { notation, source ->
            val measure = source?.time?.measure
            measure != null && (notation as? Progression)?.isLastMeasureEmpty(measure) == true
        }
        measureButtons(isRemovableState, { editMeasures { addMeasure(it) } }, { editMeasures { removeMeasure(it) } })
        button(null, modify(Attribute.AriaLabel.to("Chords"), BorderRadius1, Width(3), Height(3))) {
            icon(SvgFile.Music.small)
            setPopoverTarget(menuId, true)
        }
        popover(menuId) {
            flowBlock(editor.sheetState.tapOf { it.music.key }) { key -> chordMenu(key) }
        }
    }

/**
 * Renders a bar of a fixed height naming the chord of the music in [sourceState] that [model] selects, or while none is,
 * the progression [editor] edits: its measures, against the most its sections hold, its key and its time.
 */
context(config: MusicConfig, editor: NotationEditor, model: ChordEditor)
private fun ViewScope.chordStatus(sourceState: Tap<MusicSource?>) = flowBlock(
    model.selectedNotePositionState.combine(sourceState) { notePosition, source ->
        notePosition?.let { source?.tracks?.firstOrNull()?.notes?.getOrNull(it) as? ChordEvent }?.chord
    },
    // its place kept whether or not a chord is shown, so the editor never changes height
    modify(FlexRow, AlignItemsCenter, PaddingX(1), Height100Pct, OverflowClip),
) { chord ->
    val key = sourceState.now?.key ?: return@flowBlock
    chord ?: return@flowBlock notationStatus()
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
