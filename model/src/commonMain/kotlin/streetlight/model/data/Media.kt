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
import koala.model.RouteContent
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Instant
import kotlin.uuid.Uuid

/** A piece of media a user shares: text, an image, a link, or audio at [url] described by [meta]. */
@Serializable
data class Media(
    val mediaId: MediaId,
    val slug: Slug,
    override val username: Username?,
    val mediaType: MediaType,
    val title: String?,
    val subtitle: String?,
    val text: Markdown?,
    override val url: Url?,
    val meta: MediaMeta?,
    override val geoPoint: GeoPoint?,
    override val image: Image?,
    override val design: PageDesign?,
    val updatedAt: Instant,
    override val createdAt: Instant,
): Entity, RouteContent, DesignContent {
    override val label get() = title ?: "(untitled)"
    override val sublabel get() = subtitle
    override val description get() = text
    override val body get() = text ?: subtitle?.toMarkdown() ?: addedBodyOf(createdAt)
    override val links get() = url?.takeIf { mediaType == MediaType.Link }?.let { listOf(ExtraLink("link", it)) }
    override val markerId get() = mediaId.toString()
}

@Serializable
@JvmInline
value class MediaId(override val value: Uuid): RecordId {
    override fun toString() = value.toString()

    companion object {
        fun random() = MediaId(Uuid.random())
    }
}

/** The kinds of [Media]. */
enum class MediaType(label: String? = null): Labeled {
    Text,
    Image,
    Link,
    Audio;
    // Gallery
    // News,

    override val label = label ?: name
}