package streetlight.model.music.ui

import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.SectionId
import streetlight.model.music.Track
import streetlight.model.music.TrackId
import streetlight.model.music.nameOf
import streetlight.model.music.trackOrNullOf

/** The cells of a song in an overview: its [sectionCells], then the [trackCells] of each track. */
data class MusicCells(
    val sectionCells: List<SectionCell> = emptyList(),
    val trackCells: List<TrackCells> = emptyList(),
)

/** The [cells] of [track] in an overview of its song. */
data class TrackCells(
    val track: Track,
    val cells: List<SectionCell>,
)

fun MusicSheet.getMusicCells() =
    MusicCells(getSectionCells(), tracks.map { TrackCells(it, notationCellsOf(it.trackId)) })

/**
 * A section of the song as an overview draws it, [sectionId] [measures] long in the song, named [name], or a span of
 * another timeline with no section, such as a capture of a mix. A track's row
 * plays the notation or arrangement [notationId] there, each of its [lines] holding the passes of one level, the
 * notations first and each level of arrangement after.
 */
data class SectionCell(
    val sectionId: SectionId?,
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
    val measureTicks = music.meter.measure.ticks
    val track = trackOrNullOf(trackId) ?: return emptyList()
    return getSectionCells().map { cell ->
        val notationId = track.sections[cell.sectionId] ?: return@map cell
        val spans = track.notationSpansOf(notationId, measureTicks) ?: return@map cell
        val levels = spans.groupBy { it.level }
        val lines = (0..spans.maxOf { it.level }).map { level ->
            levels[level].orEmpty().flatMap { span -> track.passesOf(span, measureTicks) }
        }
        cell.copy(lines = lines, notationId = notationId)
    }
}

/**
 * The passes of [span] in this track, in measures [measureTicks] long: one for a notation, or one for each repeat of an
 * arrangement, starting past its wait.
 */
private fun Track.passesOf(span: NotationSpan, measureTicks: Int): List<NotationCell> {
    val name = nameOf(span.notationId)
    val arrangement = arrangements.firstOrNull { it.notationId == span.notationId }
        ?: return listOf(NotationCell(span.notationId, name, span.start / measureTicks.toDouble(), span.ticks / measureTicks.toDouble()))
    val wait = (arrangement.wait ?: 0) * measureTicks
    val repeats = arrangement.repeats ?: 1
    val passTicks = (span.ticks - wait) / repeats.toDouble()
    return List(repeats) { i ->
        NotationCell(span.notationId, name, (span.start + wait + i * passTicks) / measureTicks, passTicks / measureTicks)
    }
}
