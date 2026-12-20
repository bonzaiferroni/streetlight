package kampfire.model

import kampfire.api.EmailAddress
import kampfire.api.PasswordHash
import kampfire.api.TableId
import kampfire.api.Username
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * An account as it is stored, with its credentials, roles and activity.
 *
 * [disabledPasswordHash] holds the password hash while the account is locked, and [humanId] the user an agent answers to.
 */
data class UserRecord(
    val userId: TableId<Uuid>,
    val username: Username,
    val passwordHash: PasswordHash?,
    val disabledPasswordHash: PasswordHash?,
    val email: EmailAddress?, // probably should not be a property on UserRecord
    val roles: Set<UserRole>,
    val accountType: AccountType,
    val guestToken: HashedToken?,
    val activeAt: Instant,
    val createdAt: Instant,
    val updatedAt: Instant,
    val humanId: TableId<Uuid>? = null,
)

@Deprecated("Use UserRecord")
interface AuthUser {
    val userId: TableId<Uuid>
    val username: Username
    val passwordHash: PasswordHash
    val email: EmailAddress?
    val roles: Set<UserRole>
    val createdAt: Instant
    val updatedAt: Instant
}

val AuthUser.isAdmin: Boolean
    get() = UserRole.Admin in roles

val AuthUser.isUser: Boolean
    get() = UserRole.User in roles

/** The values a new account is created from, with [humanId] the user an agent answers to. */
data class UserSeed(
    val request: SignUpRequest,
    val passwordHash: PasswordHash?,
    val roles: Set<UserRole>,
    val accountType: AccountType,
    val guestToken: HashedToken?,
    val humanId: TableId<Uuid>? = null,
)

/**
 * Who an account belongs to: a guest, with no password or email, a registered user, a daemon, which never signs in,
 * or an agent, which answers to a registered user.
 */
enum class AccountType {
    Guest,
    Registered,
    Daemon,
    Agent,
}