package streetlight.model.data

import koala.model.ExtraLink
import kampfire.api.toMarkdown
import kampfire.api.Markdown
import kampfire.api.Slug
import kampfire.api.Username
import kampfire.model.GeoPoint
import kampfire.model.Labeled
import kampfire.model.Url
import koala.Image
import koala.SiteImage
import koala.model.RouteContent
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** An event with the details of its location, as a feed shows it. */
@Serializable
data class EventLocation(
    val eventId: EventId,
    val locationId: LocationId,
    val eventSlug: Slug,
    val locationSlug: Slug,
    val host: Username?,
    val scout: Username?,
    override val url: Url?,
    val eventImage: Image?,
    val title: String,
    override val description: Markdown?,
    val tags: List<EventTag>?,
    val cost: Float?,
    val status: EventStatus,
    val visibility: Int,
    override val geoPoint: GeoPoint,
    val eventLinks: List<ExtraLink>?,
    val locationName: String?,
    val locationDescription: Markdown?,
    val address: String?,
    val city: String?,
    val locationImage: Image?,
    val lightCount: Int?,
    val isLit: Boolean,
    val startsAt: Instant?,
    val endsAt: Instant?,
    val updatedAt: Instant,
    override val createdAt: Instant,
): Entity, Labeled, RouteContent {
    override val links by lazy {
        buildList {
            url?.let { url ->
                add(ExtraLink("website", url))
            }
            eventLinks?.let {
                addAll(it)
            }
        }.takeIf { it.isNotEmpty() }
    }

    override val image get() = eventImage ?: locationImage ?: SiteImage.placeholder

    val addressLine by lazy {
        addressLineOf(address, city)
    }

    override val label get() = title
    override val sublabel get() = locationLabel
    override val body get() = description ?: addressLine?.takeIf { it.isNotEmpty() }?.toMarkdown() ?: addedBodyOf(createdAt)
    override val markerId get() = eventId.toString()

    /** The most specific of [tags], or `null` when it has none. */
    val tag get() = tags?.mostSpecific()

    /** The location's name, or its address, or a placeholder. */
    val locationLabel get() = locationName ?: address ?: "(geolocation)"

    // val endsAtOrLater get() = if (endsAt != null && startsAt != null) endsAt - startsAt else null
}

/** The address and city joined as one line, leaving out what is missing. */
fun addressLineOf(address: String?, city: String?) = buildString {
    address?.let {
        append(it)
        if (city != null) {
            append(", ")
        }
    }
    city?.let {
        append(it)
    }
}.takeIf { it.isNotEmpty() }
