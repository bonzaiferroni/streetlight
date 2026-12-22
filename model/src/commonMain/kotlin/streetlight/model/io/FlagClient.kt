package streetlight.model.io

import kampfire.api.ApiTransport
import kampfire.api.getApi
import kampfire.api.postApi
import kampfire.model.Outcome
import streetlight.model.Api
import streetlight.model.data.NewFlag
import streetlight.model.data.Policy

/** The calls of `Api.Flags`. */
class FlagClient(private val transport: ApiTransport) {
    suspend fun createFlag(newFlag: NewFlag): Outcome<Unit> = transport.postApi(Api.Flags.Create, newFlag)
    suspend fun readPolicies(): Outcome<List<Policy>> = transport.getApi(Api.Flags.ReadPolicies)
}
