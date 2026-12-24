package streetlight.web.view

import kampfire.model.AccountType
import kampfire.model.tapOf
import koala.LottieFile
import koala.modifier.*
import koala.dom.*
import streetlight.model.data.GalaxyEdit
import koala.dom.component.*
import koala.dom.layout.*
import koala.model.*
import streetlight.web.layout.BodyStyle
import streetlight.web.dom.layout.formCard
import streetlight.web.dom.layout.formSubmit
import streetlight.web.model.getGalaxyEditor
import streetlight.web.dom.layout.introSection
import streetlight.web.dom.layout.mainBody
import streetlight.web.layout.mainBody
import streetlight.web.model.portal
import streetlight.web.model.session

fun ViewScope.viewGalaxyFoundry() {
    val model = app.getGalaxyEditor(GalaxyEdit(marks = emptyList()), contentScope)
    val isGuestState = session.starState.tapOf { it?.accountType == AccountType.Guest }

    mainBody("viewGalaxyFoundry.kt") {
        introSection("Galaxy Foundry", lottie = LottieFile.AstronautReading) {
            textBlock(introText1)
            textBlock(introText2)
        }

        flowBlock(isGuestState, FlexColumn) { isGuest ->
            if (isGuest) {
                guestHostRegistration("Founding a galaxy takes a registered account.")
                return@flowBlock
            }

            context(model) {
                column(BodyStyle.MainColumn) {
                    formCard("Galaxy Name") {
                        galaxyNameFormRow()
                    }
                    formCard("Description") {
                        galaxyDescriptionFormRow()
                    }
                    formCard("Map Location") {
                        galaxyMapFormRow()
                    }
                    formCard("Access") {
                        galaxyAccessFormRow()
                    }
                }
            }

            formSubmit(
                label = "Found Galaxy",
                onClick = model::submit,
                messenger = model.editMessage,
                buttonMod = Accent,
                back = MenuAction("back", onClick = portal::goBack),
            )
        }
    }
}

private val introText1 = """
A galaxy is a streetlight community where events, locations, and other posts can be shared on a map. 
As a galaxy founder, you may curate the content yourself or open it up to the community. 
"""

private val introText2 = """
Streetlight is in an early stage of development. It's current focus is our hometown, Denver.
Theoretically, your map can focus on any part of the world, but features like transit updates may not be available.
"""

