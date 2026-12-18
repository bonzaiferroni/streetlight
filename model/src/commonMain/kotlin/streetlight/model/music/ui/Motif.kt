package streetlight.model.music.ui

import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import streetlight.model.music.lengthOf
import streetlight.model.music.nameOf
import streetlight.model.music.trackOrNullOf

/** A notation or arrangement [notationId] of a track as it waits to fill a section, shown as [name], [measures] long. */
data class Motif(
    val notationId: NotationId,
    val name: String,
    val measures: Double,
)

/** The motifs of the track [trackId]: each of its notations, then each arrangement that belongs to no section. */
fun MusicSheet.motifsOf(trackId: TrackId): List<Motif> {
    val track = trackOrNullOf(trackId) ?: return emptyList()
    val measureTicks = music.meter.measure.ticks.toDouble()
    val ids = track.notations.map { it.notationId } + track.arrangements.filter { it.sectionId == null }.map { it.notationId }
    return ids.map { notationId ->
        val ticks = track.lengthOf(notationId, music.meter)?.ticks ?: 0
        Motif(notationId, track.nameOf(notationId), ticks / measureTicks)
    }
}
