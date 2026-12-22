package streetlight.web.interop

import kampfire.api.Username

import kampfire.model.UIMessage
import kampfire.model.UIMessageType
import kampfire.model.mutableTapOf
import kampfire.model.storeOf
import kampfire.model.toDataOr
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.launchEffect
import koala.dom.layout.flowBlock
import koala.dom.layout.messageBox
import koala.model.MenuAction
import koala.model.MessageStore
import koala.modifier.*
import streetlight.model.data.NewFlag
import streetlight.model.data.Policy
import streetlight.model.data.RecordType
import streetlight.web.dom.layout.formSubmit
import streetlight.web.model.api
import streetlight.web.model.session
import streetlight.web.model.toaster
import kotlinx.css.GridTemplateColumns
import kotlin.uuid.Uuid

/** A record to report, and the word the dialog names it by, as "post". A streetlighter is named by [username]. */
data class ReportTarget(
    val recordId: Uuid?,
    val recordType: RecordType,
    val label: String,
    val username: Username? = null,
)

/** The record being reported; the dialog is open while it is set. */
val reportState = storeOf<ReportTarget?>(null)

private const val SOMETHING_ELSE = "Something else"

/** The dialog for reporting a record against a policy, opened with [startReport]. */
fun ViewScope.wireReportDialog() {
    val isOpen = reportState.mutableTapOf({ it != null }) { if (it) this else null }
    dialog(isOpen) {
        val target = reportState.now ?: error("report target not found")
        val messenger = MessageStore()
        val policiesState = storeOf<List<Policy>?>(null)
        val choiceState = storeOf<String?>(null)
        val noteState = storeOf("")
        launchEffect {
            policiesState.set(api.flag.readPolicies().toDataOr(messenger) { return@launchEffect })
        }
        dialogContent("Report this ${target.label}") {
            if (session.stateNow.star == null) {
                textBlock("Sign in to report it, or tell us through Help & Feedback.")
                return@dialogContent
            }
            flowBlock(policiesState) { policies ->
                if (policies == null) return@flowBlock
                flowBlock(choiceState) { choice ->
                    // the prompt gives way to the chosen policy's own words, so the choices keep their place
                    // a definition is written with line breaks, which the message box would keep
                    val policy = policies.firstOrNull { it.label == choice }
                    val message = policy?.let { UIMessage(it.definition.replace(Regex("\\s+"), " "), label = it.label) }
                        ?: UIMessage("Please select a content policy.")
                    column(Gap(1)) {
                        // a fixed height, so the choices below keep their place as the text changes
                        messageBox(storeOf(message), Height(12))
                        // the choices share rows at equal widths, as many to a row as fit
                        grid(GridTemplateColumns("repeat(auto-fill, minmax(11rem, 1fr))"), Gap(1)) {
                            (policies.map { it.label } + SOMETHING_ELSE).forEach { label ->
                                button(label, onClick = { choiceState.set(label) }, mod = if (label == choice) Primary else Secondary)
                            }
                        }
                    }
                }
            }
            textAreaEditor(noteState, "Anything we should know? (optional)", rows = 3)
            formSubmit("report", {
                val choice = choiceState.now ?: return@formSubmit messenger.warn("Choose a rule, or Something else.")
                val note = noteState.now.trim().takeIf { it.isNotEmpty() }
                if (choice == SOMETHING_ELSE && note == null) return@formSubmit messenger.warn("Tell us what is wrong in a few words.")
                val policyId = policiesState.now?.firstOrNull { it.label == choice }?.policyId
                val newFlag = NewFlag(target.recordId, target.recordType, policyId, note, target.username).takeIf { it.isValid }
                    ?: return@formSubmit messenger.warn("The note is too long.")
                launchEffect {
                    api.flag.createFlag(newFlag).toDataOr(messenger, "Thank you. A person will look at this.", toaster) { return@launchEffect }
                    dismissReport()
                }
            }, messenger, Accent, back = MenuAction("cancel", onClick = ::dismissReport))
        }
    }
}

/** Shows [text] as an error under the form. */
private fun MessageStore.warn(text: String) = deliver(UIMessage(text, messageType = UIMessageType.Error))

/** Opens the report dialog for [target]. */
fun startReport(target: ReportTarget) {
    reportState.set(target)
}

private fun dismissReport() = reportState.set(null)
