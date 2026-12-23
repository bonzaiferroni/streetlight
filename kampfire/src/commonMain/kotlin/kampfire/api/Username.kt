package kampfire.api

import kampfire.model.Labeled
import kampfire.model.Ok
import kampfire.model.Outcome
import kampfire.model.Problem
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/** A user's public handle, made of letters, digits, `_` and `-`. */
@JvmInline
@Serializable
value class Username(override val value: String): SlugValue, LoginIdentity {
    override fun toString() = value

    companion object {
        val Empty = Username("")
        const val MAX_LENGTH = 24
        const val MIN_LENGTH = 3
        const val AGENT_SUFFIX = "_agent"
        const val DAEMON_SUFFIX = "_daemon"
    }
}

fun String.toUsername() = Username(this)

/** The case a rolled username's words are joined in, labeled in its own case. */
enum class UsernameCase(override val label: String): Labeled {
    Pascal("PascalCase"),
    Snake("snake_case"),
    Kebab("kebab-case"),
}

/** True when the length is within [Username.MIN_LENGTH] and [Username.MAX_LENGTH]. */
val Username.validUsernameLength get() = value.length in Username.MIN_LENGTH..Username.MAX_LENGTH
/** The first character that is not a letter, a digit, `_` or `-`, or `null` when there is none. */
fun Username.getInvalidCharacter() = value.firstOrNull { !it.isLetterOrDigit() && it != '_' && it != '-' }
val Username.validUsernameChars get() = getInvalidCharacter() == null
/** Whether no hyphen starts or ends the name, or sits beside another. */
val Username.validUsernameHyphens get() = !value.startsWith('-') && !value.endsWith('-') && "--" !in value
/** Whether this is the name of an agent, which every agent's name shows by its ending. */
val Username.isAgent get() = value.endsWith(Username.AGENT_SUFFIX, ignoreCase = true)
/** Whether this is the name of a daemon, which every daemon's name shows by its ending. */
val Username.isDaemon get() = value.endsWith(Username.DAEMON_SUFFIX, ignoreCase = true)
val Username.isValid get() = validUsernameLength && validUsernameChars && validUsernameHyphens

/**
 * Returns the username as [Ok] when a person may take it: its characters and length are valid and its ending is not
 * reserved. A [Problem] names the fault otherwise.
 */
fun Username.toValidOutcome(): Outcome<Username> = when {
    !validUsernameChars -> Problem("Username must be letters, numbers, _ or -")
    !validUsernameHyphens -> Problem("A hyphen can't start or end a username, or sit beside another.")
    !validUsernameLength -> Problem("Username must be within ${Username.MIN_LENGTH} and ${Username.MAX_LENGTH} characters")
    isAgent -> Problem("Names ending in ${Username.AGENT_SUFFIX} are reserved for agents.")
    isDaemon -> Problem("Names ending in ${Username.DAEMON_SUFFIX} are reserved for daemons.")
    else -> Ok(this)
}