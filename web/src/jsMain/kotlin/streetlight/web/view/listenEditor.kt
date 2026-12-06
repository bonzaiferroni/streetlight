package streetlight.web.view

import kampfire.model.tapOf
import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.row
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.ClipId
import streetlight.web.dom.component.confirmPopover
import streetlight.web.dom.layout.actionCard
import streetlight.web.model.ListenPhase
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.MusicHost
import streetlight.web.model.getListenEditor
import kotlin.uuid.Uuid

/**
 * Renders the reference clip [clipId], or one yet to record when `null`, in a card that releases the focus with
 * [setFocus]: the tracks to listen for, the deck that records and plays the clip, a button that hears it, and once it
 * is heard, its key and tempo, each picked guess applied to the music, its sections to play one by one, and the tracks
 * it heard, to add when its analysis is applied to the music. It exports the clip and its analysis.
 */
context(host: MusicHost)
fun ViewScope.listenEditor(clipId: ClipId?, setFocus: (MusicEditorFocus?) -> Unit) {
    val model = app.getListenEditor(contentScope, host, clipId)
    val listener = model.listener
    actionCard(
        label = "Reference Clip",
        level = HeadingLevel.H3,
        onBack = { setFocus(null) },
    ) {
        takeBlock(listener, listener.listenClipState.tapOf { it?.analysis != null }) { phase ->
            column(Gap(3)) {
                listenFor(listener)
                listenDeck(listener, phase)
            }
        }
        flowBlock(listener.phaseState) { phase ->
            row(Gap(1)) {
                button(if (phase == ListenPhase.Analyzing) "Analyzing" else "Analyze", { listener.analyze() })
                button("Export", { model.export() }, Secondary)
            }
        }
        flowBlock(listener.listenClipState.tapOf { it?.analysis }) { analysis ->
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
                button("Export Analysis", { model.exportAnalysis() }, Secondary)
            }
        }
    }
}
