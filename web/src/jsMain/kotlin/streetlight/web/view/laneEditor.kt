@file:OptIn(ExperimentalWasmJsInterop::class)

package streetlight.web.view

import kampfire.model.tapOf
import koala.dom.flowText
import koala.SvgFile
import koala.component.IconStyle
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import kotlinx.coroutines.flow.Flow
import kotlinx.css.pct
import streetlight.web.model.Lane
import streetlight.web.model.LaneEditor
import streetlight.web.model.MusicConfig
import streetlight.web.model.LaneSection
import streetlight.web.model.MusicHost
import streetlight.web.model.TimeWindow
import streetlight.web.model.Timeline
import streetlight.web.model.MusicPlayer
import streetlight.web.model.WaveShelf
import web.html.HTMLElement
import streetlight.web.utility.toDurationText

/** Renders the song's lanes below their player controls and timeline. */
context(config: MusicConfig, host: MusicHost, waveShelf: WaveShelf, player: MusicPlayer)
fun ViewScope.laneEditor() {
    val model = LaneEditor(contentScope, host, waveShelf, player)
    context(model, model.timeline) {
        column {
            laneControls()
            column(modify(Zen, BorderRadius1, OverflowClip)) {
                // the length of the song beside the timeline, laid out as the lanes below it
                div(modify(LaneStyle.Row, CardBg)) {
                    val durationText = model.timeline.endSecondsState.tapOf { it?.toDurationText() ?: "0:00" }
                    textBlock(durationText.now, Padding(1)).flowText(durationText, contentScope)
                    timeline()
                }
                div(modify(FlexColumn, Gap2Px, StudioStyle.Stage)) {
                    flowBlock(model.lanesState, FlexColumn) { lanes ->
                        lanes.forEach { lane(it) }
                    }
                    cursorOverlay(LaneStyle.CursorOverlay)
                }
            }
        }
    }
}

context(config: MusicConfig, model: LaneEditor)
private fun ViewScope.laneControls() = row(modify(AlignSelfCenter, AlignItemsCenter)) {
    button(SvgFile.PlayerPlay.filled, { model.play() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Play")))
    button(SvgFile.PlayerStop.filled, { model.stop() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Stop")))
    switch("lyrics", config.isLyricsShownState)
}

/** Renders [lane] as its meta panel and each of its sections, placed within the window. */
context(config: MusicConfig, model: LaneEditor)
private fun ViewScope.lane(lane: Lane) {
    lateinit var leadElement: HTMLElement
    val sections = mutableListOf<Pair<LaneSection, HTMLElement>>()
    div(LaneStyle.Row) {
        div(LaneStyle.Meta) {
            textBlock(lane.label)
            // laneToggles(lane.trackId)
        }
        div(modify(LaneStyle.Content, LaneStyle.Lane, CardBg)) {
            leadElement = div(modify(VoidBg, LaneStyle.LeadIn))
            lane.sections.forEach { section ->
                sections += section to div(modify(LaneStyle.Section, LaneStyle.RepeatSection.takeIf { section.isRepeat })) {
                    textBlock(section.label, modify(LaneStyle.SectionLabel, TextSmall))
                    notationMeasures(model.sourceState.now, lane.track, section.line, VoidBg)
                }
            }
        }
    }

    launchEffect("lane") {
        model.timeline.windowState.flow.collect { window ->
            val leadStart = (lane.sections.firstOrNull()?.startSeconds ?: lane.leadSeconds) - lane.leadSeconds
            leadElement.placeSpan(leadStart, lane.leadSeconds, window)
            sections.forEach { (section, element) -> element.placeSpan(section.startSeconds, section.durationSeconds, window) }
        }
    }
}

/** Renders the cursor as one line across every lane, in line with the cursor's place in the window, over [overlayMod]. */
context(timeline: Timeline)
fun ViewScope.cursorOverlay(overlayMod: Modifier = StudioStyle.CursorOverlay) {
    val ratioState = timeline.cursorRatioState ?: return
    lateinit var lineElement: HTMLElement
    div(overlayMod) {
        lineElement = div(StudioStyle.CursorLine)
    }
    placeAt(lineElement, ratioState.flow)
}

/** Keeps [element] at each ratio of [ratioFlow] along its container. */
private fun ViewScope.placeAt(element: HTMLElement, ratioFlow: Flow<Double>) {
    launchEffect("placeAt") {
        ratioFlow.collect { element.setStyle(Css.Left.of((it * 100).pct)) }
    }
}

/** Places this element across [window], [durationSeconds] from [startSeconds], running past its edges to keep its scale. */
fun HTMLElement.placeSpan(startSeconds: Double, durationSeconds: Double, window: TimeWindow) {
    setStyle(Css.Left.of((window.toRatio(startSeconds) * 100).pct))
    setStyle(Css.Width.of((durationSeconds / window.spanSeconds * 100).pct))
}
