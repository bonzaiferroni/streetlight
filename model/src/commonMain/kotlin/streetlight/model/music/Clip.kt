package streetlight.model.music

import kampfire.model.Url
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

/**
 * A recorded take [bars] measures long, played at [bpm] in [time] and sounding in [soundingKey], whose downbeat falls
 * [leadSeconds] into the recording, sung to the notation [notationId] of the track [trackId], or the whole track when
 * [notationId] is `null`, or to neither for a free take. A take scored against its notation strayed by
 * [drift]. The [name] is for human eyes, and the [url] is its public home once shared.
 */
@Serializable
data class Clip(
    val clipId: ClipId,
    val name: String,
    val bpm: Int,
    val time: TimeSignature,
    val soundingKey: Key,
    val bars: Int,
    val leadSeconds: Double,
    val url: Url? = null,
    val trackId: TrackId? = null,
    val notationId: NotationId? = null,
    val drift: Drift? = null,
)

/**
 * Binds the clip [clipId] to the track [trackId] of the music [musicId]: to its notation [notationId], or to the whole
 * track when `null`. A track or notation holds one clip at most.
 */
@Serializable
data class TrackClip(
    val musicId: MusicId,
    val trackId: TrackId,
    val notationId: NotationId?,
    val clipId: ClipId,
)

/** Binds the clip [clipId] to the music [musicId] as a reference to listen to and analyze. */
@Serializable
data class ListenClip(
    val musicId: MusicId,
    val clipId: ClipId,
)

@JvmInline @Serializable
value class ClipId(val value: Uuid) {
    override fun toString() = value.toString()
    companion object { fun random() = ClipId(Uuid.random()) }
}
