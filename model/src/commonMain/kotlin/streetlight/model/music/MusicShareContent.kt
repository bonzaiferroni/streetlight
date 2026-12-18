package streetlight.model.music

import kotlinx.serialization.Serializable
import streetlight.model.data.StarId

/**
 * A [music] of [song] as it is shared, with its [tracks] when its [shareStatus] is public. It belongs to [starId],
 * which the server fills in, `null` on its way there.
 */
@Serializable
data class MusicShareContent(
    val song: Song,
    val music: Music,
    val tracks: List<Track>,
    val shareStatus: ShareStatus,
    val starId: StarId? = null,
) {
    /** Whether the song has a title and an artist, the meter is one the server can hold, and each track is the music's. */
    val isValid get() = song.title.isNotBlank() && song.artist.isNotBlank()
            && music.meter.beats in METER_BEATS && music.meter.beatUnit in METER_BEAT_UNITS
            && tracks.all { it.musicId == music.musicId }
}
