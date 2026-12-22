package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.modifier.*
import streetlight.web.dom.layout.centeredText
import streetlight.web.model.AccountEditor

/** The welcome of a new guest: what they can do, how long their account lasts, and whether their posts go with it. */
context(model: AccountEditor)
fun ViewScope.guestWelcome(onContinue: () -> Unit) = column(AlignItemsCenter) {
    centeredText(WELCOME_INTRO)
    centeredText("Your guest account is only available on this device. We delete it after 30 days without activity.")
    column(modify(AlignItemsCenter, Gap0)) {
        sweepPostsCheckBox()
        centeredText("You can change this setting on your account page.")
    }
    button("Continue", onContinue, Primary)
}

/** The welcome of a new registered user. */
fun ViewScope.registeredWelcome(onContinue: () -> Unit) = column(AlignItemsCenter) {
    centeredText(WELCOME_INTRO)
    button("Continue", onContinue, Primary)
}

private const val WELCOME_INTRO = "You can now post, comment and join galaxies."
