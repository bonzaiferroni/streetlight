package streetlight.model.data

import kampfire.api.Slug
import kampfire.api.Username
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** A venue or event that a streetlighter has claimed as its host, for an admin to look over. */
@Serializable
data class HostClaim(
    val name: String,
    val slug: Slug,
    val host: Username,
    val hostedAt: Instant?,
    val claimType: ClaimType,
)

enum class ClaimType { Location, Event }
