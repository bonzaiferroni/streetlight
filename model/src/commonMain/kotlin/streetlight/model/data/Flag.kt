package streetlight.model.data

import kampfire.api.Username
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Instant
import kotlin.uuid.Uuid

/** A user's report that a record breaks a policy. */
@Serializable
data class Flag(
    val flagId: FlagId,
    val flaggerId: StarId,
    val policyId: PolicyId?,
    val recordId: Uuid,
    val recordType: RecordType,
    val note: String?,
    val recordText: String?,
    val resolvedAt: Instant?,
    val updatedAt: Instant,
    val createdAt: Instant,
)

/**
 * An open [flag] as an admin reads it, with the [reporter], the [policyLabel], and the site path of the record. A
 * message's text is kept on the flag, as `recordText`, since the chat is private.
 */
@Serializable
data class FlagReport(
    val flag: Flag,
    val reporter: Username?,
    val policyLabel: String?,
    val recordPath: String?,
)

/**
 * The caller's report that a record breaks a policy, with a [note] in their own words. A streetlighter is named by
 * [username] in place of [recordId].
 */
@Serializable
data class NewFlag(
    val recordId: Uuid?,
    val recordType: RecordType,
    val policyId: PolicyId?,
    val note: String?,
    val username: Username? = null,
) {
    val isValid get() = (note?.length ?: 0) <= MAX_FLAG_NOTE_LENGTH &&
        (recordId != null || recordType == RecordType.Star && username != null)
}

const val MAX_FLAG_NOTE_LENGTH = 2000

@Serializable
@JvmInline
value class FlagId(override val value: Uuid): RecordId {
    companion object {
        fun random() = FlagId(Uuid.random())
    }
}