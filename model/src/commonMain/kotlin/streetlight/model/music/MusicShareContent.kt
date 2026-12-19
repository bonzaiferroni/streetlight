package streetlight.model.music

import kampfire.api.Username
import kotlinx.serialization.Serializable

/**
 * A [music] of [song] as it is shared, with its [tracks] when its [shareStatus] is public. It belongs to the star
 * [username], which the server fills in, `null` on its way there.
 */
@Serializable
data class MusicShareContent(
    val song: Song,
    val music: Music,
    val tracks: List<Track>,
    val shareStatus: ShareStatus,
    val username: Username? = null,
) {
    /** Whether the song has a title and an artist, the meter is one the server can hold, and each track is the music's. */
    val isValid get() = song.title.isNotBlank() && song.artist.isNotBlank()
            && music.meter.beats in METER_BEATS && music.meter.beatUnit in METER_BEAT_UNITS
            && tracks.all { it.musicId == music.musicId }
}
