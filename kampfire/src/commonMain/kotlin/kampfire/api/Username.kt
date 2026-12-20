package kampfire.api

import kampfire.model.Ok
import kampfire.model.Outcome
import kampfire.model.Problem
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/** A user's public handle, made of letters, digits and `_`. */
@JvmInline
@Serializable
value class Username(override val value: String): SlugValue, LoginIdentity {
    override fun toString() = value

    companion object {
        val Empty = Username("")
        const val MAX_LENGTH = 24
        const val MIN_LENGTH = 3
        const val AGENT_ENDING = "_agent"
        const val DAEMON_ENDING = "_daemon"
    }
}

fun String.toUsername() = Username(this)

/** True when the length is within [Username.MIN_LENGTH] and [Username.MAX_LENGTH]. */
val Username.validUsernameLength get() = value.length in Username.MIN_LENGTH..Username.MAX_LENGTH
/** The first character that is not a letter, a digit or `_`, or `null` when there is none. */
fun Username.getInvalidCharacter() = value.firstOrNull { !it.isLetterOrDigit() && it != '_' }
val Username.validUsernameChars get() = getInvalidCharacter() == null
/** Whether this is the name of an agent, which every agent's name shows by its ending. */
val Username.isAgent get() = value.endsWith(Username.AGENT_ENDING, ignoreCase = true)
/** Whether this is the name of a daemon, which every daemon's name shows by its ending. */
val Username.isDaemon get() = value.endsWith(Username.DAEMON_ENDING, ignoreCase = true)
val Username.isValid get() = validUsernameLength && validUsernameChars

/**
 * Returns the username as [Ok] when a person may take it: its characters and length are valid and its ending is not
 * reserved. A [Problem] names the fault otherwise.
 */
fun Username.toValidOutcome(): Outcome<Username> = when {
    !validUsernameChars -> Problem("Username must be letters, numbers, or _")
    !validUsernameLength -> Problem("Username must be within ${Username.MIN_LENGTH} and ${Username.MAX_LENGTH} characters")
    isAgent -> Problem("Names ending in ${Username.AGENT_ENDING} are reserved for agents.")
    isDaemon -> Problem("Names ending in ${Username.DAEMON_ENDING} are reserved for daemons.")
    else -> Ok(this)
}