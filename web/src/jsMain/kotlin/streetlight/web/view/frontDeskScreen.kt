package streetlight.web.view

import koala.SiteImage
import koala.dom.*
import koala.dom.component.*
import koala.dom.layout.*
import koala.model.NullContent
import streetlight.model.ui.FrontDeskRoute
import streetlight.web.dom.layout.mainBody
import streetlight.web.layout.mainBody
import streetlight.web.layout.pageHeader
import streetlight.web.model.session

fun ViewScope.frontDeskScreen() {
    mainBody("frontDeskScreen.kt") {
        pageHeader("Help & Feedback", "The Front Desk", SiteImage.FrontDesk)

        flowBlock(session.starState) { star ->
            lazyTabs {
                tab("Help") {
                    textBlock("yer help")
                }
                tab("Feedback") {
                    viewFeedbackHub()
                }
                tab("Report a bug") {
                    viewBugReporter()
                }
                if (star?.isAdmin == true) tab("Reports") {
                    viewReports()
                }
                if (star?.isAdmin == true) tab("Claims") {
                    viewClaims()
                }
            }
        }
    }
}

fun RouteScope.viewFrontDeskRoute() {
    routeBlock<FrontDeskRoute, NullContent> {
        frontDeskScreen()
    }
}
