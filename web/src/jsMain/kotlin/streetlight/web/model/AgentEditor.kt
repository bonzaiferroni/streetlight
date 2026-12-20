package streetlight.web.model

import kampfire.api.toUsername
import kampfire.model.Messenger
import kampfire.model.mutableTapOf
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kampfire.utils.launch
import koala.model.Toaster
import koala.utility.DropWhileBusy
import kotlinx.coroutines.CoroutineScope
import streetlight.model.data.AgentKey
import streetlight.model.data.AgentStatus
import streetlight.model.io.AgentClient

/** Creates the signed-in user's agent, gives it a new key, and shuts it off. */
class AgentEditor(
    private val scope: CoroutineScope,
    private val api: AgentClient,
    private val toaster: Toaster,
) {
    private val work = DropWhileBusy()
    private val state = storeOf(AgentEditorState())
    val stateNow get() = state.now

    val nameField = state.mutableTapOf({ it.name }) { copy(name = it) }
    val stageState = state.tapOf { it.stage }

    init {
        scope.launch("read agent status") {
            val status = api.readStatus().toDataOr(toaster) { return@launch }
            state.set { copy(status = status, isLoaded = true) }
        }
    }

    fun createAgent(messenger: Messenger) {
        work.launch(scope, ::createAgent.name) {
            messenger.deliverSending()
            val key = api.create(stateNow.name.trim().toUsername()).toDataOr(messenger) { return@launch }
            state.set { copy(status = AgentStatus(key.username, true), agentKey = key) }
        }
    }

    fun renewKey(messenger: Messenger) {
        work.launch(scope, ::renewKey.name) {
            messenger.deliverSending()
            val key = api.renewKey().toDataOr(messenger) { return@launch }
            state.set { copy(status = AgentStatus(key.username, true), agentKey = key) }
        }
    }

    fun shutOff(messenger: Messenger) {
        work.launch(scope, ::shutOff.name) {
            messenger.deliverSending()
            api.shutOff().toDataOr(messenger) { return@launch }
            state.set { copy(status = status?.copy(isActive = false), agentKey = null) }
        }
    }

    /** Puts the key away once its message is copied. */
    fun clearKey() = state.set { copy(agentKey = null) }
}

data class AgentEditorState(
    val status: AgentStatus? = null,
    val agentKey: AgentKey? = null,
    val name: String = "",
    val isLoaded: Boolean = false,
) {
    val stage get() = when {
        !isLoaded -> AgentStage.Loading
        status == null -> AgentStage.NotCreated
        agentKey != null -> AgentStage.KeyIssued
        status.isActive -> AgentStage.Active
        else -> AgentStage.ShutOff
    }
}

/** The point a user has reached in bringing their agent to the site. */
enum class AgentStage {
    Loading,
    NotCreated,
    KeyIssued,
    Active,
    ShutOff,
}
