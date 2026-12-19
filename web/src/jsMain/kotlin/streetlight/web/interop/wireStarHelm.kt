package streetlight.web.interop

import koala.Svg
import koala.SvgFile
import koala.modifier.*
import koala.dom.*
import koala.model.WebRoute
import koala.component.button
import koala.component.heading3
import koala.component.icon
import koala.component.image
import kampfire.model.setTrue
import koala.component.closePopoverOnClick
import koala.interop.toggleRootModifierWithTransition
import kotlinx.html.onClick
import streetlight.model.data.Star
import streetlight.model.ui.InboxRoute
import streetlight.model.ui.StarDashRoute
import streetlight.model.ui.StarRoute
import streetlight.model.ui.StarConfigRoute
import streetlight.web.model.SessionClient
import streetlight.web.page.AppOverlay
import streetlight.web.page.HelmBar
import streetlight.web.page.StarHelm
import web.dom.document
import web.html.HTMLElement
import koala.dom.component.*
import koala.interop.*
import koala.dom.layout.*
import streetlight.web.page.PopoverId
import streetlight.web.utility.element
import streetlight.web.model.session
import streetlight.web.view.starGate
import streetlight.web.view.signInForm
import streetlight.web.model.getUserCreator

/** Fills both star helms: the menu of the signed-in star, or the sign-in panel. */
fun ViewScope.wireStarHelm() {
    val barElement = document.body.querySelector(StarHelm.StarBarHelm) ?: error("star helm content not found")
    wireStarHelm(barElement)
    // val panelElement = document.body.querySelector(StarHelm.StarPanelHelm) ?: error("star bar element not found")
    // wireStarHelm(panelElement)
}

fun ViewScope.wireStarHelm(element: HTMLElement) {
    wireBlock("wire-star-nav", element) {
        starGate(
            baseContent = {
                someonePanel()
            }
        ) {
            starPanel()
        }
    }
}

private val RowMod = modify(AlignItemsCenter, PaddingLeft(3), JustifyContentEnd)

context(star: Star)
private fun ViewScope.starPanel() {
    val session = app.get<SessionClient>()

    column(AlignItemsEnd) {
        row(RowMod) {
            navigation(StarRoute(star.username)) {
                closePopoverOnClick(StarHelm.PopoverId)

                heading3(star.username.value)
            }

            button(modify(AriaLabel("Close account menu"), HelmBar.IconMod)) {
                closePopoverOnClick(StarHelm.PopoverId)

                image(star.image?.thumb, modify(OpacityHigh, Size100P, BorderRadius50P))
            }
        }

        // calendar route goes here
        routeItem(StarDashRoute(), "Dashboard", SvgFile.Dashboard.large)
        routeItem(StarConfigRoute(), "Account", SvgFile.User.large)
        routeItem(InboxRoute, "Inbox", SvgFile.Mail.large)

        // button({
        //     toggleRootModifierWithTransition(AppOverlay.RevealRightPanel.identifier)
        // }) {
        //     closePopoverOnClick(StarHelm.PopoverId)

        //     row(RowMod) {
        //         textBlock("Pin menu")
        //         icon(SvgFile.PanelRight.large, HelmBar.IconMod)
        //     }
        // }

        button(session::signOut) {
            closePopoverOnClick(StarHelm.PopoverId)

            row(RowMod) {
                textBlock("Sign out", WhiteSpaceNoWrap)
                icon(SvgFile.SignOut.large, HelmBar.IconMod)
            }
        }
    }
}

private fun ViewScope.routeItem(route: WebRoute, text: String, svg: Svg) {
    navigation(route) { // filler content
        closePopoverOnClick(StarHelm.PopoverId)

        row(RowMod) {
            textBlock(text)
            icon(svg, HelmBar.IconMod)
        }
    }
}

private fun ViewScope.someonePanel() {
    column(MinWidth(32)) {
        row(RowMod) {
            heading3("Someone")
            button(modify(AriaLabel("Close account menu"), HelmBar.IconMod, FadeLoop)) {
                onClick = StarHelm.ClosePopover.block

                image(SvgFile.Someone, modify(OpacityHigh, Size100P, BorderRadius50P))
            }
        }

        context(app.getUserCreator(contentScope)) {
            signInForm()
        }

        //   tabs(Id("someone-tabs")) {
        //       tab("Sign in") {
        //           gateForm()
        //       }
        //       tab("Alternative") {
        //           // calendar route goes here
        //           navigation(SiteConfigRoute) { // filler content
        //               onClick = StarHelmKey.ClosePopover
//
        //               row(RowMod + Width32) {
        //                   textBlock("Using Streetlight while signed-out", modify(TextAlignRight))
        //                   icon(SvgFile.Info.small, HelmBarKey.IconMod)
        //               }
        //           }
//
        //           navigation(SiteConfigRoute) { // filler content
        //               onClick = StarHelmKey.ClosePopover
//
        //               row(RowMod) {
        //                   textBlock("Settings")
        //                   icon(SvgFile.Settings, HelmBarKey.IconMod)
        //               }
        //           }
        //       }
        //   }
    }
}

// fun AppScope.gateForm() {
        // val gate = app.get<StarSession>()
        // val cred = app.get<CredentialStore>()
//
        // column {
        //    textField(
        //        label = "username/email",
        //        onValue = cred::setUsername,
        //        placeholder = "username/email",
        //        flow = cred.usernameFlow
        //    ) {
        //        autoComplete = "username"
        //    }
        //    textField(
        //        label = "password",
        //        onValue = cred::setPassword,
        //        placeholder = "password",
        //        flow = cred.passwordFlow
        //    ) {
        //        type = InputType.password
        //        autoComplete = "password"
        //    }
        //    checkBox("Stay signed in", cred::setStayLoggedIn, cred.stayLoggedInFlow)
        //    row {
        //        button("sign in", mod = modify(Accent), onClickEvent = {
        //            gate.signIn()
        //        })
        //    }
        // }
// }

