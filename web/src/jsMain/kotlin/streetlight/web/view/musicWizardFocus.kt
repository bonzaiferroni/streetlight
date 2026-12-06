package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.textField
import koala.dom.layout.wizardAsk
import koala.dom.layout.wizardCard
import koala.dom.layout.wizardFoot
import koala.layout.WizardStyle
import koala.model.MenuAction
import kotlinx.coroutines.launch
import streetlight.model.music.MusicSheet
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.model.ui.MusicWizardRoute
import streetlight.web.model.MusicWizard
import streetlight.web.model.MusicWizardStage
import streetlight.web.model.getMusicWizard
import streetlight.web.model.portal

/** Renders the wizard that makes a music from a take of it, on the music of [initialSheet], or one yet to name. */
fun ViewScope.musicWizardFocus(initialSheet: MusicSheet?) {
    val model = app.getMusicWizard(contentScope, initialSheet)
    context(model) {
        wizardCard(
            stage = model.stageState,
            title = model.titleState,
            untitled = "New song",
            onStage = model::setStage,
            onClose = { portal.go(MusicStudioIndexRoute) },
        ) { stage ->
            when (stage) {
                MusicWizardStage.Name -> nameStage()
            }
        }
    }
}

/** Renders the stage that asks the music's name, which rises into the wizard's title once given. */
context(model: MusicWizard)
private fun ViewScope.nameStage() {
    val submit = {
        contentScope.launch { model.submitName()?.let { portal.go(MusicWizardRoute(it)) } }
        Unit
    }
    wizardAsk("What's the song called?", "You can change it later.")
    textField(model.nameState, placeholder = "Song title", textMod = WizardStyle.Answer, onEnterSubmit = submit)
    wizardFoot(next = MenuAction("Next", onClick = submit))
}
