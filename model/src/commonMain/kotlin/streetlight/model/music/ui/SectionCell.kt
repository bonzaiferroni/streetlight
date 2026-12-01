package streetlight.model.music.ui

import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.SectionId
import streetlight.model.music.Track
import streetlight.model.music.TrackId
import streetlight.model.music.nameOf
import streetlight.model.music.trackOrNullOf

/** The cells of a song in an overview: its [sectionCells], then the [trackCells] of each track. */
data class MusicTable(
    val sectionCells: List<SectionCell> = emptyList(),
    val trackCells: List<TrackCells> = emptyList(),
)

/** The [cells] of [track] in an overview of its song. */
data class TrackCells(
    val track: Track,
    val cells: List<SectionCell>,
)

fun MusicSheet.getMusicTable() =
    MusicTable(getSectionCells(), tracks.map { TrackCells(it, notationCellsOf(it.trackId)) })

/**
 * A section of the song as an overview draws it, [sectionId] [measures] long in the song, named [name]. A track's row
 * plays the notation or arrangement [notationId] there, each of its [lines] holding the passes of one level, the
 * notations first and each level of arrangement after.
 */
data class SectionCell(
    val sectionId: SectionId,
    val name: String,
    val measures: Int,
    val lines: List<List<NotationCell>> = emptyList(),
    val notationId: NotationId? = null,
)

/**
 * A notation or arrangement [notationId] played through once in a cell, [measures] long from [start] measures in, shown
 * as [name].
 */
data class NotationCell(
    val notationId: NotationId,
    val name: String,
    val start: Double,
    val measures: Double,
)

fun MusicSheet.getSectionCells() = music.arrangement.map { sectionId ->
    val measures = music.sections.firstOrNull { it.sectionId == sectionId }?.measures ?: 0
    SectionCell(sectionId, music.nameOf(sectionId), measures)
}

fun MusicSheet.notationCellsOf(trackId: TrackId): List<SectionCell> {
    val measureTicks = music.time.measure.ticks
    val track = trackOrNullOf(trackId) ?: return emptyList()
    return getSectionCells().map { cell ->
        val notationId = track.sections[cell.sectionId] ?: return@map cell
        val spans = track.notationSpansOf(notationId, measureTicks) ?: return@map cell
        val levels = spans.groupBy { it.level }
        val lines = (0..spans.maxOf { it.level }).map { level ->
            levels[level].orEmpty().map { span ->
                NotationCell(span.notationId, track.nameOf(span.notationId), span.start / measureTicks.toDouble(), span.ticks / measureTicks.toDouble())
            }
        }
        cell.copy(lines = lines, notationId = notationId)
    }
}
