package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.row
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.modifier.*
import koala.page.Id
import streetlight.web.dom.component.confirmPopover
import streetlight.web.dom.layout.actionCard
import streetlight.web.model.ListenFocus
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.MusicHost
import streetlight.web.model.getListenEditor
import kotlin.uuid.Uuid

/**
 * Renders the reference clip of [focus] in a card that releases the focus with [setFocus]: the tracks to listen for,
 * the deck that records and plays the clip, a button that analyzes it, and once it is analyzed, its key and tempo, each
 * picked guess applied to the music, its sections to play one by one, and the tracks it heard, to add when its
 * analysis is applied to the music. It exports the clip and its analysis.
 */
context(host: MusicHost)
fun ViewScope.listenEditor(focus: ListenFocus, setFocus: (MusicEditorFocus?) -> Unit) {
    val model = app.getListenEditor(contentScope, host, focus)
    val listener = model.listener
    actionCard(
        label = "Reference Clip",
        level = HeadingLevel.H3,
        onBack = { setFocus(null) },
    ) {
        flowBlock(listener.phaseState) { phase ->
            column(Gap(3)) {
                listenFor(listener)
                listenDeck(listener, phase)
            }
        }
        flowBlock(listener.isAnalyzingState) { isAnalyzing ->
            row(Gap(1)) {
                button(if (isAnalyzing) "Analyzing" else "Analyze", { listener.analyze() })
            }
        }
        flowBlock(listener.analysisState) { analysis ->
            if (analysis == null) return@flowBlock
            column(HeardCardStyle.Grid) {
                guessCards(listener)
                sectionsCard(listener)
                tracksCard(listener)
            }
            val applyId = Id(Uuid.random().toString())
            confirmPopover(applyId, "Replace the music's sections and arrangement, and add the tracks picked?", "Apply") {
                model.applyToMusic()
            }
            row(Gap(1)) {
                button("Apply to Music", block = { setPopoverTarget(applyId, true) })
                button("Export Audio", { model.exportAudio() }, Secondary)
                button("Export Analysis", { model.exportAnalysis() }, Secondary)
            }
        }
    }
}
