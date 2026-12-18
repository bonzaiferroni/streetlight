package streetlight.model.music.ui

import streetlight.model.music.Mix
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import streetlight.model.music.nameOf
import streetlight.model.music.trackOf

/**
 * The session of a [Mix] in ticks from its start: a lead-in [leadTicks] long, its [captures] one after another, then
 * the whole music from its first downbeat at [performanceTick] to [endTick]. The click sounds until [clickEndTick].
 */
data class MixTimeline(
    val leadTicks: Int,
    val captures: List<MixCapture>,
    val performanceTick: Int,
    val endTick: Int,
    val clickEndTick: Int,
)

/**
 * A capture of the notation [notationId] of the track [trackId], [ticks] long from its first downbeat at [startTick]
 * with [pickupTicks] before it, played again from each of [playTicks]: the downbeat of each time the track plays it, and
 * of each loop under the captures after it while it keeps time.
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
 *
 * A capture that keeps time loops end to end from its end, each loop whole and ending by the performance's pickup, and
 * the click stops at the end of the first.
 */
fun MusicSource.mixTimelineOf(mix: Mix, leadMeasures: Int): MixTimeline {
    val measureTicks = meter.measure.ticks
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
    val timekeeperIds = mix.items.filter { it.keepsTime }.map { it.notationId }.toSet()
    val loopEndTick = performanceTick - pickup.ticks
    val placed = captures.map { capture ->
        val loopTicks = if (capture.notationId in timekeeperIds && capture.ticks > 0) {
            generateSequence(capture.startTick + capture.ticks) { it + capture.ticks }
                .takeWhile { it + capture.ticks <= loopEndTick }.toList()
        } else emptyList()
        capture.copy(playTicks = loopTicks + capture.playTicks.map { performanceTick + it })
    }
    val endTick = performanceTick + duration
    return MixTimeline(
        leadTicks = leadTicks,
        captures = placed,
        performanceTick = performanceTick,
        endTick = endTick,
        clickEndTick = placed.firstOrNull { it.notationId in timekeeperIds }?.let { it.startTick + it.ticks } ?: endTick,
    )
}

/** The first downbeat at or after [tick], on a grid of [measureTicks] from the session's start. */
private fun downbeatAfter(tick: Int, measureTicks: Int) = (tick + measureTicks - 1) / measureTicks * measureTicks

/**
 * The overview of [timeline], a mix of this sheet: a cell for each capture, then the song's sections for its
 * performance, each track's row showing only what the mix plays again there.
 */
fun MusicSheet.mixCellsOf(timeline: MixTimeline): MusicCells {
    val measureTicks = music.meter.measure.ticks
    val capturedIds = timeline.captures.map { it.notationId }.toSet()
    fun captureCellOf(capture: MixCapture, trackId: TrackId?): SectionCell {
        val name = trackOf(capture.trackId).nameOf(capture.notationId)
        val measures = (capture.ticks + measureTicks - 1) / measureTicks
        if (trackId == null) return SectionCell(null, name, measures)
        val own = if (trackId == capture.trackId) {
            listOf(NotationCell(capture.notationId, name, 0.0, capture.ticks / measureTicks.toDouble()))
        } else emptyList()
        // the loops of a capture keeping time that play under this one
        val loops = timeline.captures.filter { it.trackId == trackId && it != capture }.flatMap { other ->
            val otherName = trackOf(other.trackId).nameOf(other.notationId)
            other.playTicks.filter { it >= capture.startTick && it < capture.startTick + capture.ticks }.map { tick ->
                NotationCell(other.notationId, otherName, (tick - capture.startTick) / measureTicks.toDouble(), other.ticks / measureTicks.toDouble())
            }
        }
        return SectionCell(null, name, measures, listOf(own, loops).filter { it.isNotEmpty() })
    }
    return MusicCells(
        sectionCells = timeline.captures.map { captureCellOf(it, null) } + getSectionCells(),
        trackCells = tracks.map { track ->
            val performed = notationCellsOf(track.trackId).map { cell ->
                cell.copy(lines = cell.lines.take(1).map { passes -> passes.filter { it.notationId in capturedIds } })
            }
            TrackCells(track, timeline.captures.map { captureCellOf(it, track.trackId) } + performed)
        },
    )
}
