package streetlight.web.interop

import kampfire.api.Username
import kampfire.model.mutableTapOf
import kampfire.model.storeOf
import kampfire.model.toDataOr
import koala.dom.*
import koala.dom.component.*
import koala.model.*
import koala.modifier.*
import streetlight.web.dom.layout.formSubmit
import streetlight.web.model.api
import streetlight.web.model.toaster

/** The streetlighter about to be blocked; the dialog is open while it is set. */
private val blockState = storeOf<Username?>(null)

/** The dialog that confirms a block, opened with [startBlock]. */
fun ViewScope.wireBlockDialog() {
    val isOpen = blockState.mutableTapOf({ it != null }) { if (it) this else null }
    dialog(isOpen) {
        val username = blockState.now ?: error("username not found")
        val messenger = MessageStore()
        dialogContent("Block $username?") {
            textBlock("They won't be able to message you.")
            formSubmit("block", {
                launchEffect {
                    api.star.block(username).toDataOr(messenger) { return@launchEffect }
                    toaster.toast("Blocked.")
                    blockState.set(null)
                }
            }, messenger, Danger, back = MenuAction("cancel", onClick = { blockState.set(null) }))
        }
    }
}

/** Opens the dialog that confirms blocking [username]. */
fun startBlock(username: Username) {
    blockState.set(username)
}
