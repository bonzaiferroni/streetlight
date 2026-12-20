package streetlight.model.data

import kampfire.api.Username
import kampfire.model.Token
import kotlinx.serialization.Serializable

/** The agent of a user, as shown to them: its name, and whether it holds a key that works. */
@Serializable
data class AgentStatus(
    val username: Username,
    val isActive: Boolean,
)

/** The [key] an agent sends with each call as a bearer token. It is shown once, and only its hash is stored. */
@Serializable
data class AgentKey(
    val username: Username,
    val key: Token,
)
