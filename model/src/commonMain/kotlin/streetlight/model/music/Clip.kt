package streetlight.model.music

import kampfire.model.Url
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import streetlight.model.music.analysis.ListenAnalysis
import kotlin.jvm.JvmInline
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * A recording of [type], [bars] measures long, played at [bpm] in [meter] and sounding in [soundingKey], whose downbeat falls
 * [leadSeconds] into the recording, sung to the notation [notationId] of the track [trackId], or the whole track when
 * [notationId] is `null`, or to neither for a free take. A take scored against its notation strayed by
 * [drift]. A take of the mix [mixId] of the music [musicId] was recorded at [recordedAt]. The [name] is for human eyes,
 * and the [url] is its public home once shared.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Clip(
    val clipId: ClipId,
    val name: String,
    val bpm: Int,
    @JsonNames("time") val meter: Meter,
    val soundingKey: Key,
    val bars: Int,
    val leadSeconds: Double,
    val url: Url? = null,
    val trackId: TrackId? = null,
    val notationId: NotationId? = null,
    val drift: Drift? = null,
    val type: ClipType = ClipType.Take,
    val recordedAt: Instant? = null,
    val musicId: MusicId? = null,
    val mixId: MixId? = null,
)

/** The purpose of a [Clip]: a take sung or played to a notation, or a reference listened to and analyzed. */
@Serializable
enum class ClipType { Take, Listen }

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

/**
 * Binds the clip [clipId], recorded at [recordedAt], to the music [musicId] as a reference to listen to, with its
 * latest [analysis], or `null` before the first.
 */
@Serializable
data class ListenClip(
    val musicId: MusicId,
    val clipId: ClipId,
    val recordedAt: Instant,
    val analysis: ListenAnalysis? = null,
)

@JvmInline @Serializable
value class ClipId(val value: Uuid) {
    override fun toString() = value.toString()
    companion object { fun random() = ClipId(Uuid.random()) }
}
