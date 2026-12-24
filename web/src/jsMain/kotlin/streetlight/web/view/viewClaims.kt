package streetlight.web.view

import kabinet.utils.toAgoFormat
import koala.SvgFile
import koala.dom.*
import koala.dom.component.*
import koala.dom.layout.*
import koala.modifier.*
import streetlight.model.data.ClaimType
import streetlight.model.data.HostClaim
import streetlight.model.ui.EventRoute
import streetlight.model.ui.LocationRoute
import streetlight.model.ui.StarRoute
import streetlight.web.dom.layout.centeredText
import streetlight.web.layout.cell
import streetlight.web.layout.cellGrid
import streetlight.web.model.ClaimDesk
import streetlight.web.model.api
import streetlight.web.model.toaster

/** The host claims on locations and events, newest first. */
fun ViewScope.viewClaims() {
    val model = ClaimDesk(contentScope, api.location, toaster)
    flowBlock(model.claimsState, modify(FlexColumn, MarginTop(1))) { claims ->
        when {
            claims == null -> Unit
            claims.isEmpty() -> centeredText("No claims yet.")
            else -> claims.forEach { claimCard(it) }
        }
    }
}

private fun ViewScope.claimCard(claim: HostClaim) {
    column(Card) {
        cellGrid {
            cell(SvgFile.SomeoneSmall, claim.host.value, StarRoute(claim.host))
            claim.hostedAt?.let { cell(SvgFile.Clock.small, it.toAgoFormat()) }
            when (claim.claimType) {
                ClaimType.Location -> cell(SvgFile.Building.small, claim.name, LocationRoute(claim.slug))
                ClaimType.Event -> cell(SvgFile.Calendar.small, claim.name, EventRoute(claim.slug))
            }
        }
    }
}
