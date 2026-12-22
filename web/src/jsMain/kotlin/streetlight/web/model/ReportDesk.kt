package streetlight.web.model

import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kampfire.utils.launch
import koala.model.Toaster
import kotlinx.coroutines.CoroutineScope
import streetlight.model.data.FlagId
import streetlight.model.data.FlagReport
import streetlight.model.io.FlagClient

/** The open reports, for an admin to read and close. */
class ReportDesk(
    private val scope: CoroutineScope,
    private val api: FlagClient,
    private val toaster: Toaster,
) {
    private val state = storeOf(ReportDeskState())

    val reportsState = state.tapOf { it.reports }

    init {
        scope.launch(::refresh) { refresh() }
    }

    /** Closes the report [flagId] and takes it off the list. */
    fun close(flagId: FlagId) {
        scope.launch(::close) {
            api.resolve(flagId).toDataOr(toaster) { return@launch }
            state.set { copy(reports = reports?.filter { it.flag.flagId != flagId }) }
        }
    }

    private suspend fun refresh() {
        val reports = api.readOpen().toDataOr(toaster) { return }
        state.set { copy(reports = reports) }
    }
}

/** The open [reports], null until read. */
data class ReportDeskState(
    val reports: List<FlagReport>? = null,
)
