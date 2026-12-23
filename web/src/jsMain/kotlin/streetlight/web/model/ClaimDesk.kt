package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kampfire.utils.launch
import koala.model.Toaster
import kotlinx.coroutines.CoroutineScope
import streetlight.model.data.HostClaim
import streetlight.model.io.LocationClient

/** The host claims on locations and events, newest first, for an admin to look over. */
class ClaimDesk(
    private val scope: CoroutineScope,
    private val api: LocationClient,
    private val toaster: Toaster,
) {
    private val state = storeOf(ClaimDeskState())

    val claimsState = state.tapOf { it.claims }

    init {
        scope.launch(::refresh) { refresh() }
    }

    private suspend fun refresh() {
        val claims = api.readHostClaims().toDataOr(toaster) { return }
        state.set { copy(claims = claims) }
    }
}

/** The host [claims], null until read. */
data class ClaimDeskState(
    val claims: List<HostClaim>? = null,
)
