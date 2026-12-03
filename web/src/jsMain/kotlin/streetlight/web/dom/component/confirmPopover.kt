package streetlight.web.dom.component

import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.popover
import koala.dom.component.textBlock
import koala.modifier.*
import koala.page.Id

/** A popover with [id] asking [text], whose button labeled [confirmText] closes it and calls [onConfirm]. */
fun ViewScope.confirmPopover(id: Id, text: String, confirmText: String, onConfirm: () -> Unit) {
    popover(id) { popover ->
        column(modify(Padding(2), AlignItemsCenter)) {
            textBlock(text)
            button(confirmText, {
                popover.close()
                onConfirm()
            }, Danger)
        }
    }
}
