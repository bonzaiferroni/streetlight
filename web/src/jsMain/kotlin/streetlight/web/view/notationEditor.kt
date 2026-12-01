package streetlight.web.view

import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.storeOf
import koala.dom.ViewScope
import koala.dom.launchEffect
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.markdown.textEditor
import koala.model.HeadingLevel
import koala.modifier.*
import streetlight.model.music.ChordTrack
import streetlight.model.music.DrumTrack
import streetlight.model.music.LyricTrack
import streetlight.model.music.MelodyTrack
import streetlight.model.music.Track
import streetlight.model.music.text.NotationError
import streetlight.model.music.ui.MeasureLine
import streetlight.web.dom.layout.actionCard
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.MusicHost
import streetlight.web.model.MusicPlayer
import streetlight.web.model.NotationEditor
import streetlight.web.model.NotationFocus
import streetlight.web.model.NotationView
import streetlight.web.model.leadSecondsOf
import web.html.HTMLElement

/**
 * Renders the notation of [focus] alone in a card under its name and its track's icon, with an up arrow that hands
 * [setFocus] its track as it now stands: its text and its notes.
 */
context(config: MusicConfig, host: MusicHost, player: MusicPlayer)
fun ViewScope.notationEditor(focus: NotationFocus, setFocus: (MusicEditorFocus?) -> Unit) {
    val track = host.readTrack(focus.notationId)
    val model = NotationEditor(contentScope, config.notationStyleState, focus.notationId, host, player)
    actionCard(
        label = model.nameState.now,
        level = HeadingLevel.H3,
        mod = modify(track.trackType.color.bg, OutlineLow),
        svg = track.trackType.svg.large,
        key = focus.notationId.toString(),
        onBack = { setFocus(null) },
    ) {
        card(modify(PaperBg, Outline, BorderRadius1)) {
            row(modify(AlignItemsCenter)) {
                switch("study", model.isActiveStudy)
            }
            notationPanes(track.notationLabel, model.notationTextEditor.textState, model.errorsState, config.notationViewState) {
                notationStrip(model)
            }
        }
    }
}

/** Renders the notation of [model] as one strip under its timeline, which scrolls the strip through its window. */
context(config: MusicConfig)
private fun ViewScope.notationStrip(model: NotationEditor) = column(modify(Zen, BorderRadius1, OverflowClip)) {
    context(model.timeline) { timeline(LaneStyle.Row) }
    flowBlock(model.musicSourceState) { source ->
        val track = source?.tracks?.firstOrNull() ?: return@flowBlock
        lateinit var stripElement: HTMLElement
        div(LaneStyle.Row) {
            div(LaneStyle.Meta) { textBlock(track.name) }
            div(modify(LaneStyle.Content, LaneStyle.Lane, CardBg)) {
                // every measure on the one line, the pickup as measure 0
                stripElement = div(LaneStyle.Section) {
                    notationMeasures(source, track, MeasureLine(0, source.measureCount + 1), VoidBg)
                }
            }
        }
        launchEffect("notationStrip") {
            model.timeline.windowState.flow.collect { window ->
                stripElement.placeSpan(leadSecondsOf(source), source.duration * source.secondsPerTick, window)
            }
        }
    }
}

/**
 * Renders the text in [textState], then [output], what the text reads as, then its [errorsState], each part as
 * [viewState] shows it. The errors go with the text. Showing both, a wide pane puts the notes beside the text.
 */
private fun ViewScope.notationPanes(
    label: String,
    textState: MutableTap<String>,
    errorsState: Tap<List<NotationError>>,
    viewState: Tap<NotationView> = storeOf(NotationView.Both),
    output: ViewScope.() -> Unit,
) {
    flowBlock(viewState, StudioStyle.Panes) { view ->
        // a lone part keeps the whole width, so only both parts split
        val split = StudioStyle.SplitPanes.takeIf { view == NotationView.Both }
        div(modify(StudioStyle.PanesGrid, split)) {
            if (view != NotationView.NotesOnly) {
                textEditor(textState, label, modify(MonoFont, StudioStyle.TextPane), spellcheck = false)
            }
            if (view != NotationView.TextOnly) div(StudioStyle.NotesPane) { output() }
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
}
