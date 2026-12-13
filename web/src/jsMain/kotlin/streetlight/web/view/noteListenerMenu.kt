package streetlight.web.view

import kampfire.model.tapOf
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.flowText
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.modifier.*
import streetlight.web.model.ListenPhase
import streetlight.web.model.NotationEditor
import streetlight.web.model.NoteListener

/**
 * Renders [listener] under a heading with its record button, then how many notes it has, and once it stops, the
 * buttons that clear them and that add them to the phrase [editor] edits.
 */
context(editor: NotationEditor, listener: NoteListener)
fun ViewScope.noteListenerMenu() = column(Gap0) {
    row(modify(AlignItemsCenter, Padding(1), ZenBg)) {
        heading(HeadingLevel.H4, "Listener", Flex1)
        iconToggle(
            "Record",
            listener.phaseState.tapOf { it == ListenPhase.Recording },
            SvgFile.PlayerStop.filled,
            SvgFile.PlayerRecord.filled,
            { listener.toggleRecord() },
        )
    }
    row(modify(AlignItemsCenter, Padding(1), Gap(1))) {
        val countText = listener.notesState.tapOf { if (it.size == 1) "1 note" else "${it.size} notes" }
        textBlock(countText.now, modify(TextSmall, Flex1)).flowText(countText, contentScope)
        flowBlock(listener.phaseState, modify(FlexRow, Gap(1))) { phase ->
            if (phase != ListenPhase.Recorded) return@flowBlock
            button("dump", { listener.dumpZip() })
            button("clear", { listener.clear() })
            button("add", {
                listener.phraseWithNotes()?.let { editor.update(it) }
                listener.clear()
            })
        }
    }
}
