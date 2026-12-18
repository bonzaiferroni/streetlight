package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A drum groove heard in a section: the steps of a bar of [stepsPerBar], four to a beat, where the [kick], the
 * [snare] and the [hiHat] are struck, each counted from the downbeat.
 */
@Serializable
data class HeardGroove(val stepsPerBar: Int, val kick: List<Int>, val snare: List<Int>, val hiHat: List<Int>)

/**
 * The groove of each of [sections] on [grid], from [hits]: each hit placed on the nearest sixteenth of its bar, and a
 * step kept when it is struck in at least [STRUCK_SHARE] of the section's whole bars, so a hit missed in one bar is
 * outvoted by the rest.
 */
fun heardGroovesOf(hits: DrumHits, grid: BeatGrid, sections: List<ClipSection>): List<HeardGroove> {
    if (grid.beatSeconds.size < 2) return emptyList()
    val stepsPerBar = grid.meter.beats * STEPS_PER_BEAT
    return sections.map { section ->
        val firstBar = barOf(section.startBeat, grid, ceiling = true)
        val bars = firstBar until barOf(section.endBeat, grid, ceiling = false)
        val stepsOf = { seconds: List<Double> ->
            val struck = mutableMapOf<Int, MutableSet<Int>>()
            for (second in seconds) {
                val step = ((beatPositionOf(second, grid) - grid.downbeatPhase) * STEPS_PER_BEAT).roundToInt()
                val bar = step.floorDiv(stepsPerBar)
                if (bar in bars) struck.getOrPut(step.mod(stepsPerBar)) { mutableSetOf() }.add(bar)
            }
            struck.filterValues { it.size >= STRUCK_SHARE * bars.count() }.keys.sorted()
        }
        if (bars.isEmpty()) HeardGroove(stepsPerBar, emptyList(), emptyList(), emptyList())
        else HeardGroove(stepsPerBar, stepsOf(hits.kick), stepsOf(hits.snare), stepsOf(hits.hiHat))
    }
}

/** The bar of [grid] that [beat] falls in, or the first bar starting at or after it when [ceiling]. */
private fun barOf(beat: Int, grid: BeatGrid, ceiling: Boolean): Int {
    val bars = (beat - grid.downbeatPhase).toDouble() / grid.meter.beats
    return if (ceiling) ceil(bars).toInt() else floor(bars).toInt()
}

private const val STEPS_PER_BEAT = 4
private const val STRUCK_SHARE = 0.5
