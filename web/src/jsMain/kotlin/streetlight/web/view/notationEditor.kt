package streetlight.web.view

import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import koala.dom.ViewScope
import koala.dom.flowText
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.layout.itemsBlock
import koala.dom.markdown.textEditor
import koala.SvgFile
import koala.model.HeadingLevel
import koala.model.IconAction
import koala.modifier.*
import streetlight.model.music.ChordTrack
import streetlight.model.music.DrumTrack
import streetlight.model.music.LyricTrack
import streetlight.model.music.MelodyTrack
import streetlight.model.music.NotationId
import streetlight.model.music.PolyTrack
import streetlight.model.music.Progression
import streetlight.model.music.Track
import streetlight.model.music.text.NotationError
import streetlight.model.music.ui.MeasureLine
import streetlight.model.music.ui.MusicSource
import streetlight.web.dom.layout.actionCard
import streetlight.web.dom.layout.cardExpandKey
import streetlight.web.dom.layout.actionRow
import streetlight.web.model.ArrangementEditor
import streetlight.web.model.ChordEditor
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.MusicHost
import streetlight.web.model.MusicPlayer
import streetlight.web.model.NotationEditor
import streetlight.web.model.PolyEditor
import streetlight.web.model.MelodyEditor
import streetlight.web.model.NotationFocus
import streetlight.web.model.NotationView
import streetlight.web.model.TimeWindow
import streetlight.web.model.Timeline
import streetlight.web.model.notationLeadSecondsOf
import web.html.HTMLElement

/**
 * Renders the notation or arrangement of [focus] in a card under its name and its track's icon, with an up arrow that
 * hands [setFocus] its track as it now stands: an arrangement's notes whole, then each notation it plays, its text and
 * its notes.
 */
context(config: MusicConfig, host: MusicHost, player: MusicPlayer)
fun ViewScope.notationEditor(focus: NotationFocus, setFocus: (MusicEditorFocus?) -> Unit) {
    val track = host.readTrack(focus.notationId)
    val model = ArrangementEditor(focus.notationId, host, player)
    actionCard(
        label = model.nameState.now,
        level = HeadingLevel.H3,
        mod = modify(ColorBg(track.trackType.pigment, 50), OutlineLow, expand(cardExpandKey(focus.notationId.toString()))),
        svg = track.trackType.svg.large,
        icons = listOf(IconAction(SvgFile.PlayerPlay.large, "Play") { model.play() }),
        onBack = { setFocus(null) },
    ) {
        card(modify(PaperBg, Outline, BorderRadius1)) {
            row(modify(AlignItemsCenter)) {
                switch("study", model.isActiveStudy)
                if (model.isArrangement) repeatsSlider(model)
            }
            if (model.isArrangement) notationStrip(model.musicSourceState, model.timeline)
            itemsBlock(model.notationIdsState) { notationId -> notationItem(notationId, track, model.isArrangement) }
        }
    }
}

/** Renders the repeats of the arrangement of [model] as a slider, with the count beside it. */
private fun ViewScope.repeatsSlider(model: ArrangementEditor) = row(modify(AlignItemsCenter, Flex1)) {
    textBlock("repeats", TextSmall)
    slider(model.repeatsState, model.repeatsRangeState, mod = Flex1)
    textBlock(model.repeatsState.now.toString(), TextSmall).flowText(model.repeatsState.tapOf { it.toString() }, contentScope)
}

/**
 * Renders the notation [notationId] of [track] through its text and its notes, under its name and an action that plays
 * it when [isNamed].
 */
context(config: MusicConfig, host: MusicHost, player: MusicPlayer)
private fun ViewScope.notationItem(notationId: NotationId, track: Track, isNamed: Boolean) {
    val model = NotationEditor(contentScope, config.notationStyleState, notationId, host, player)
    if (isNamed) actionRow(
        label = model.nameState.now,
        icons = listOf(IconAction(SvgFile.PlayerPlay.small, "Play") { model.play() }),
        background = null,
    )
    notationPanes(track.notationLabel, model.notationTextEditor.textState, model.errorsState, config.notationViewState) {
        when (track) {
            is ChordTrack -> context(model, ChordEditor(model.notationState.tapOf { it as? Progression })) {
                chordEditor(notationId, model.musicSourceState, track.trackType, model.timeline)
            }
            is PolyTrack -> context(model, PolyEditor()) {
                polyEditor(model.musicSourceState, track.trackType, model.timeline)
            }
            else -> context(model, MelodyEditor()) {
                melodyEditor(notationId, model.musicSourceState, track.trackType, model.timeline)
            }
        }
    }
}

/** Renders the music in [sourceState] as one strip under the timeline of [model], which scrolls it through its window. */
context(config: MusicConfig)
private fun ViewScope.notationStrip(sourceState: Tap<MusicSource?>, model: Timeline) = column(modify(Zen, BorderRadius1, OverflowClip)) {
    context(model) { timeline() }
    flowBlock(sourceState) { source ->
        val track = source?.targetTrack ?: return@flowBlock
        lateinit var stripElement: HTMLElement
        // the void reaches the lane's whole width, under the lead-in and pickup as well as the measures
        div(modify(LaneStyle.Content, LaneStyle.Lane, VoidBg)) {
            // every measure on the one line, the pickup as measure 0
            stripElement = div(LaneStyle.Section) {
                notationMeasures(source, track, MeasureLine(0, source.measureCount + 1))
            }
        }
        fun place(window: TimeWindow) =
            stripElement.placeSpan(notationLeadSecondsOf(source), source.duration * source.secondsPerTick, window)
        // placed as it is built, so the frame before the effect runs shows it in place
        place(model.windowState.now)
        launchEffect("notationStrip") { model.windowState.flow.collect { place(it) } }
    }
}

/**
 * Renders the text in [textState], then [notationContent], what the text reads as, then its [errorsState], each part as
 * [viewState] shows it. The errors go with the text. Showing both, a wide pane puts the notes beside the text.
 */
private fun ViewScope.notationPanes(
    label: String,
    textState: MutableTap<String>,
    errorsState: Tap<List<NotationError>>,
    viewState: Tap<NotationView> = storeOf(NotationView.Both),
    notationContent: ViewScope.() -> Unit,
) {
    flowBlock(viewState, StudioStyle.Panes) { view ->
        // a lone part keeps the whole width, so only both parts split
        val split = StudioStyle.SplitPanes.takeIf { view == NotationView.Both }
        div(modify(StudioStyle.PanesGrid, split)) {
            if (view != NotationView.NotesOnly) {
                textEditor(textState, label, modify(MonoFont, StudioStyle.TextPane), spellcheck = false)
            }
            if (view != NotationView.TextOnly) div(StudioStyle.NotesPane) { notationContent() }
            if (view != NotationView.NotesOnly) {
                flowBlock(errorsState, StudioStyle.ErrorsPane) { errors ->
                    errors.forEach { textBlock("Line ${it.line}: ${it.message}", modify(TextSmall, InkDimFg)) }
                }
            }
        }
    }
}

/** The name of the text the track's notations are written in. */
private val Track.notationLabel get() = when (this) {
    is ChordTrack -> "chords"
    is MelodyTrack -> "jianpu"
    is LyricTrack -> "lyrics"
    is DrumTrack -> "drums"
    is PolyTrack -> "abc"
}
