package streetlight.web.view

import kampfire.api.Markdown
import koala.SvgFile
import koala.modifier.*
import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.filigree
import koala.dom.layout.flowBlock
import koala.dom.flowModifier
import koala.dom.markdown.markdown
import koala.dom.component.row
import koala.dom.markdown.markdownEditor
import koala.component.heading1
import koala.markdown.EditorStyle
import kampfire.model.storeOf
import kampfire.model.toggle
import streetlight.web.utility.localStoreOf
import streetlight.web.dom.page.appFooter
import streetlight.web.layout.sourcePathView

fun ViewScope.editorSandbox() {
    filigree {
        heading1("Yer Sandbox")
    }

    val textState = localStoreOf("sandbox-md", Markdown(""))
    val isEditingState = storeOf(true)
    val isSwyg = storeOf(false)
    column {
        row(JustifyContentEnd) {
            button(SvgFile.Magic.filled, "Add text", {
                textState.set { Markdown("$value!") }
            })
            button(SvgFile.Eye.large, "Toggle preview", isSwyg::toggle)
            button(SvgFile.Edit.filled, "Toggle editing", isEditingState::toggle)
        }
        flowBlock(isEditingState, modify(Magic, Scale)) { isEditing ->
            when (isEditing) {
                true -> markdownEditor(textState, "sandbox").flowModifier(isSwyg, EditorStyle.SWYG, contentScope)
                else -> markdown(textState.now)
            }
        }
    }

    appFooter(sourcePathView("editorSandbox.kt"))
}