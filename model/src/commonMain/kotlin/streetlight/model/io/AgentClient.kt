package streetlight.model.io

import kampfire.api.ApiTransport
import kampfire.api.Username
import kampfire.api.getApi
import kampfire.api.postApi
import kampfire.model.Outcome
import streetlight.model.Api
import streetlight.model.data.AgentKey
import streetlight.model.data.AgentStatus

/** The calls of `Api.Agents`. */
class AgentClient(private val transport: ApiTransport) {
    suspend fun create(name: Username): Outcome<AgentKey> = transport.postApi(Api.Agents.Create, name)
    suspend fun readStatus(): Outcome<AgentStatus?> = transport.getApi(Api.Agents.Read)
    suspend fun renewKey(): Outcome<AgentKey> = transport.postApi(Api.Agents.RenewKey, Unit)
    suspend fun shutOff(): Outcome<Unit> = transport.postApi(Api.Agents.ShutOff, Unit)
}
