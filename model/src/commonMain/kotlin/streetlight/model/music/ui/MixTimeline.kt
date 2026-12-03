package streetlight.model.music.ui

import streetlight.model.music.Mix
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import streetlight.model.music.nameOf
import streetlight.model.music.trackOf

/**
 * The session of a [Mix] in ticks from its start: a lead-in [leadTicks] long, its [captures] one after another, then
 * the whole music from its first downbeat at [performanceTick] to [endTick].
 */
data class MixTimeline(
    val leadTicks: Int,
    val captures: List<MixCapture>,
    val performanceTick: Int,
    val endTick: Int,
)

/**
 * A capture of the notation [notationId] of the track [trackId], [ticks] long from its first downbeat at [startTick]
 * with [pickupTicks] before it, played again from each of [playTicks], each the downbeat of a time the track plays it.
 */
data class MixCapture(
    val notationId: NotationId,
    val trackId: TrackId,
    val startTick: Int,
    val ticks: Int,
    val pickupTicks: Int,
    val playTicks: List<Int>,
) {
    /** The tick the capture's audio starts at, its pickup included. */
    val windowTick get() = startTick - pickupTicks
}

/**
 * The timeline of [mix] over this source of the whole song, after a lead-in of [leadMeasures]. Each capture and the
 * performance start on a downbeat of the session, the first one whose pickup clears what came before. An item whose
 * notation the song no longer holds is skipped.
 */
fun MusicSource.mixTimelineOf(mix: Mix, leadMeasures: Int): MixTimeline {
    val measureTicks = time.measure.ticks
    val leadTicks = leadMeasures * measureTicks
    var clearTick = leadTicks
    val captures = mix.items.mapNotNull { item ->
        val track = tracks.firstOrNull { trackSource -> trackSource.notations.any { it.notationId == item.notationId } }
            ?: return@mapNotNull null
        val spans = track.notations.filter { it.notationId == item.notationId }
        val span = spans.first()
        // the first capture's pickup falls in the lead-in, as a study's does
        val startTick = if (clearTick == leadTicks) leadTicks else downbeatAfter(clearTick + span.pickup.ticks, measureTicks)
        clearTick = startTick + span.ticks
        MixCapture(item.notationId, track.trackId, startTick, span.ticks, span.pickup.ticks, spans.map { it.start })
    }
    val performanceTick = if (captures.isEmpty()) leadTicks else downbeatAfter(clearTick + pickup.ticks, measureTicks)
    return MixTimeline(
        leadTicks = leadTicks,
        captures = captures.map { capture -> capture.copy(playTicks = capture.playTicks.map { performanceTick + it }) },
        performanceTick = performanceTick,
        endTick = performanceTick + duration,
    )
}

/** The first downbeat at or after [tick], on a grid of [measureTicks] from the session's start. */
private fun downbeatAfter(tick: Int, measureTicks: Int) = (tick + measureTicks - 1) / measureTicks * measureTicks

/**
 * The overview of [timeline], a mix of this sheet: a cell for each capture, then the song's sections for its
 * performance, each track's row showing only what the mix plays again there.
 */
fun MusicSheet.mixTableOf(timeline: MixTimeline): MusicTable {
    val measureTicks = music.time.measure.ticks
    val capturedIds = timeline.captures.map { it.notationId }.toSet()
    fun captureCellOf(capture: MixCapture, trackId: TrackId?): SectionCell {
        val track = trackOf(capture.trackId)
        val name = track.nameOf(capture.notationId)
        val measures = (capture.ticks + measureTicks - 1) / measureTicks
        val lines = if (trackId == capture.trackId) {
            listOf(listOf(NotationCell(capture.notationId, name, 0.0, capture.ticks / measureTicks.toDouble())))
        } else emptyList()
        return SectionCell(null, name, measures, lines)
    }
    return MusicTable(
        sectionCells = timeline.captures.map { captureCellOf(it, null) } + getSectionCells(),
        trackCells = tracks.map { track ->
            val performed = notationCellsOf(track.trackId).map { cell ->
                cell.copy(lines = cell.lines.take(1).map { passes -> passes.filter { it.notationId in capturedIds } })
            }
            TrackCells(track, timeline.captures.map { captureCellOf(it, track.trackId) } + performed)
        },
    )
}
