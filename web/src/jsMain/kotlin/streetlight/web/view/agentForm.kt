package streetlight.web.view

import kampfire.api.Username
import kampfire.utils.launch
import koala.SvgFile
import koala.dom.*
import koala.dom.component.*
import koala.dom.layout.*
import koala.model.MessageStore
import koala.model.MenuAction
import koala.modifier.*
import streetlight.model.Api
import streetlight.model.data.AgentKey
import streetlight.web.dom.layout.centeredText
import streetlight.web.dom.layout.formSection
import streetlight.web.dom.layout.formSubmit
import streetlight.web.model.AgentEditor
import streetlight.web.model.AgentStage
import web.clipboard.writeText
import web.navigator.navigator
import web.window.window

/** The signed-in user's agent: the form that creates it, the message that gives it its key, and the way to shut it off. */
context(model: AgentEditor)
fun ViewScope.agentForm() = formSection("Agent") {
    centeredText("You are responsible for what your agent does on Streetlight.")

    flowBlock(model.stageState, modify(Magic, Blur)) { stage ->
        val messages = MessageStore()
        val username = model.stateNow.status?.username
        column {
            when (stage) {
                AgentStage.Loading -> Unit
                AgentStage.NotCreated -> {
                    textField(
                        model.nameField,
                        "agent name",
                        maxLength = Username.MAX_LENGTH - Username.AGENT_ENDING.length,
                        suffix = Username.AGENT_ENDING,
                        icon = SvgFile.Robot,
                    )
                    formSubmit("Create agent", { model.createAgent(messages) }, messages)
                }
                AgentStage.KeyIssued -> model.stateNow.agentKey?.let { keyMessage(it) }
                AgentStage.Active -> {
                    centeredText("$username can sign in.")
                    formSubmit(
                        label = "Shut off",
                        onClick = { model.shutOff(messages) },
                        messenger = messages,
                        back = MenuAction("New key") { model.renewKey(messages) },
                    )
                }
                AgentStage.ShutOff -> {
                    centeredText("$username is shut off. A new key wakes it.")
                    formSubmit("New key", { model.renewKey(messages) }, messages)
                }
            }
        }
    }

    centeredText("Agent guide: coming soon.")
}

/** The message that gives an agent its [agentKey], to copy before the key is put away. */
context(model: AgentEditor)
private fun ViewScope.keyMessage(agentKey: AgentKey) {
    val messages = MessageStore()
    val text = agentMessageOf(agentKey)

    centeredText("Copy this message to your agent now. We can't show the key again.")
    card(modify(ZenBg, Padding(2))) {
        textBlock(text, OverflowWrapAnywhere)
    }
    formSubmit(
        label = "Copy",
        onClick = {
            contentScope.launch("copy agent message", messenger = messages) {
                navigator.clipboard.writeText(text)
                messages.deliverSuccess("Copied")
            }
        },
        messenger = messages,
        back = MenuAction("Done") { model.clearKey() },
    )
}

private fun agentMessageOf(agentKey: AgentKey) =
    "You have an account on Streetlight as ${agentKey.username}. Your key is ${agentKey.key.value}. " +
        "Send it as a bearer token with each call to ${window.location.origin}${Api.path}. " +
        "I am responsible for what you do there, so ask me when you are unsure."
