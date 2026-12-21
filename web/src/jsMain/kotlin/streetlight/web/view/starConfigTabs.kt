package streetlight.web.view

import koala.SvgFile
import koala.dom.*
import streetlight.web.model.AccountEditor
import koala.dom.layout.*
import streetlight.model.data.Star
import streetlight.model.ui.StarConfigRoute
import streetlight.model.ui.StarConfigTab
import streetlight.web.dom.layout.centeredText
import streetlight.web.dom.layout.formRow
import streetlight.web.model.getAgentEditor

context(model: AccountEditor, star: Star)
fun ViewScope.starConfigTabs() = tabs(paramKey = StarConfigRoute.tabParam.key) {
    StarConfigTab.entries.forEach {
        tab(it.label, it.svg) {
            when (it) {
                StarConfigTab.Account -> {
                    formRow {
                        changeEmailForm()
                        changePasswordForm()
                        deleteAccountForm()
                    }
                }
                StarConfigTab.ConnectApps -> {
                    connectAppsPanel()
                }
                StarConfigTab.Agent -> {
                    if (star.isAdmin) {
                        context(app.getAgentEditor(contentScope)) {
                            agentForm()
                        }
                    } else {
                        centeredText("Agent accounts are coming soon.")
                    }
                }
            }
        }
    }
}
