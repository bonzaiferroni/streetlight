package streetlight.model.music.ui

import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.SectionId
import streetlight.model.music.TrackId
import streetlight.model.music.sectionIdsOf
import streetlight.model.music.trackOrNullOf

/**
 * What a [MusicSource] is a snapshot of: the track [trackId], the section [sectionId] and the notation [notationId],
 * each the whole music when `null`. A target holding a notation holds its track, and a section it plays in, when
 * [targetOf] builds it.
 */
data class MusicTarget(
    val trackId: TrackId? = null,
    val sectionId: SectionId? = null,
    val notationId: NotationId? = null,
)

/** The [MusicTarget] of the notation [notationId], with its track and the first section it plays in, `null` for none. */
fun MusicSheet.targetOf(notationId: NotationId): MusicTarget? {
    val track = trackOrNullOf(notationId) ?: return null
    return MusicTarget(track.trackId, track.sectionIdsOf(notationId).firstOrNull(), notationId)
}
