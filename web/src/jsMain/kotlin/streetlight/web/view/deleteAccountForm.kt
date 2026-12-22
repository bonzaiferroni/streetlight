package streetlight.web.view

import kampfire.model.AccountType
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.checkBox
import koala.dom.component.column
import koala.dom.component.navigation
import koala.dom.component.textField
import koala.dom.layout.flowBlock
import koala.model.MenuAction
import koala.model.MessageStore
import koala.model.toElementId
import koala.modifier.*
import kotlinx.html.InputType
import streetlight.web.dom.layout.centeredText
import streetlight.web.dom.layout.formSection
import streetlight.web.dom.layout.formSubmit
import streetlight.web.model.AccountEditor
import streetlight.web.model.SiteDoc
import streetlight.web.model.route

/** Whether the account's posts go with it, and a button that deletes the account once confirmed. */
context(model: AccountEditor)
fun ViewScope.deleteAccountForm() = formSection("Delete account") {
    val messages = MessageStore()

    column(AlignItemsCenter) {
        sweepPostsCheckBox()

        flowBlock(model.isDeletingField, modify(Magic, Blur)) { isDeleting ->
            when (isDeleting) {
                true -> confirmDeletionForm(messages)
                else -> button("Delete account", { model.isDeletingField.set(true) }, Danger)
            }
        }
    }
}

/** The choice to delete the account's posts with it, beside a link to the policy. */
context(model: AccountEditor)
fun ViewScope.sweepPostsCheckBox() {
    checkBox(model.sweepPostsField, "Delete my posts with my account")
    deletionPolicyLink("more info")
}

/** A link to the policy on deleted accounts, opened in a new tab to keep what is typed in a form. */
fun ViewScope.deletionPolicyLink(label: String) =
    navigation(label, "${SiteDoc.Privacy.route.toRelativePath()}#${SiteDoc.DeletionTitle.toElementId().identifier}") {
        target = "_blank"
    }

context(model: AccountEditor)
private fun ViewScope.confirmDeletionForm(messages: MessageStore) = column {
    centeredText("Your account will be deleted now. This can't be undone.")
    if (model.stateNow.account.accountType != AccountType.Guest) {
        textField(model.verifyPasswordField, "current password", icon = SvgFile.Key) {
            type = InputType.password
        }
    }
    formSubmit(
        label = "Delete account",
        onClick = { model.deleteAccount(messages) },
        messenger = messages,
        buttonMod = Danger,
        back = MenuAction("back") {
            messages.clear()
            model.isDeletingField.set(false)
        },
    )
}
