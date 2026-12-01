package streetlight.web.view

import kampfire.model.tapOf
import kampfire.api.isValid
import kampfire.api.toSlug
import kampfire.model.CoreProblem
import kampfire.model.toDataOr
import koala.dom.*
import koala.component.div
import kampfire.model.MutableTap
import kampfire.model.mutableTapOf
import streetlight.model.data.LocationConfig
import streetlight.model.data.SubdomainConfig
import koala.dom.component.*
import koala.dom.layout.*
import koala.model.*
import streetlight.web.model.api
import streetlight.web.dom.layout.centeredText
import streetlight.web.dom.layout.formColumn
import streetlight.web.dom.layout.formRow
import streetlight.web.dom.layout.formSection
import streetlight.web.dom.layout.formSubmit

fun ViewScope.locationSettingsForm(configState: MutableTap<LocationConfig>) = formColumn {
    formRow {
        subdomainSection(configState)
        div { }
    }
}

fun ViewScope.subdomainSection(configState: MutableTap<LocationConfig>) = formSection("subdomain") {
    val subdomainState = configState.mutableTapOf({ it.subdomain?.value ?: "" }) { copy(subdomain = it.toSlug())}
    val messages = MessageStore()

    centeredText("A subdomain provides easy access to your Streetlight page.")
    textField(subdomainState)
    val currentText = subdomainState.tapOf { "currently: $it.streetlight.ing" }
    textBlock(currentText.now).flowText(currentText, contentScope)
    formSubmit("save", {
         val slug = subdomainState.now.takeIf { it.isNotBlank() }?.toSlug() ?: return@formSubmit
         if (!slug.isValid()) {
             messages.deliver(CoreProblem.InvalidSlug)
             return@formSubmit
         }
         val locationId = configState.now.locationId
        launchEffect {
            messages.deliverSending()
            api.location.configSubdomain(SubdomainConfig(locationId, slug)).toDataOr(messages, "Subdomain is active.") { return@launchEffect }
            configState.set { copy(subdomain = slug) }
        }
    }, messages)
}