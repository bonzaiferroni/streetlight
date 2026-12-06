package streetlight.model.music

import kampfire.model.Url
import kotlinx.serialization.Serializable
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenAnalysis
import kotlin.jvm.JvmInline
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * A recording of [type], [bars] measures long, played at [bpm] in [time] and sounding in [soundingKey], whose downbeat falls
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
    val type: ClipType = ClipType.Take,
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
 * Binds the clip [clipId], recorded at [recordedAt], to the music [musicId] as a reference to listen to, with the
 * tracks the user [expectedTracks] it to hold and its latest [analysis], or `null` before the first.
 */
@Serializable
data class ListenClip(
    val musicId: MusicId,
    val clipId: ClipId,
    val recordedAt: Instant,
    val expectedTracks: ExpectedTracks = ExpectedTracks(),
    val analysis: ListenAnalysis? = null,
)

/** Whether the clip's analysis listened for each track the user expects of it. */
val ListenClip.isAnalyzed get() = analysis?.heardFor?.let { heard ->
    with(expectedTracks) {
        (!chords || heard.chords) && (!melody || heard.melody) && (!bass || heard.bass) && (!drums || heard.drums)
    }
} ?: false

@JvmInline @Serializable
value class ClipId(val value: Uuid) {
    override fun toString() = value.toString()
    companion object { fun random() = ClipId(Uuid.random()) }
}
