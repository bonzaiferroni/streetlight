package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.PolyNote
import streetlight.model.music.end
import kotlin.math.abs

/**
 * The [notes] of a passage, in its order, shared between a higher hand and a lower one, or all in one hand when those
 * sounding together never spread past an octave.
 *
 * Notes struck together are split at the pitch that keeps each hand nearest where it has been playing, within an octave,
 * and with the fewest notes of different lengths to hold at once.
 */
internal fun handsOf(notes: List<PolyNote>): List<List<PolyNote>> {
    val struckByStart = notes.groupBy { it.start }
    // the hands begin at the edges of the first spread too wide for one
    val spread = struckByStart.keys.firstNotNullOfOrNull { start ->
        notes.filter { it.start <= start && it.end > start }.map { it.interval.semitones }.takeIf { it.max() - it.min() > REACH }
    } ?: return listOf(notes)
    val high = Hand(spread.max().toDouble())
    val low = Hand(spread.min().toDouble())
    for ((start, struck) in struckByStart) {
        val split = (0..struck.size).minBy { low.costOf(start, struck.take(it)) + high.costOf(start, struck.drop(it)) }
        low.play(start, struck.take(split))
        high.play(start, struck.drop(split))
    }
    return listOf(high.notes, low.notes)
}

/** A hand playing around the pitch [center], in semitones as an interval counts them. */
private class Hand(private var center: Double) {
    val notes = mutableListOf<PolyNote>()
    private var held = emptyList<PolyNote>()

    /** The cost of striking [struck] at [start], over what the hand still holds. */
    fun costOf(start: Beats, struck: List<PolyNote>): Double {
        val holding = held.filter { it.end > start }
        if (struck.isEmpty()) return if (holding.isEmpty()) IDLE_COST else 0.0
        val pitches = (struck + holding).map { it.interval.semitones }
        val excess = (pitches.max() - pitches.min() - REACH).coerceAtLeast(0)
        // each length struck beyond the first, and any note held through them, wants a line of its own
        val extraLines = struck.distinctBy { it.beats }.size - 1 + if (holding.isEmpty()) 0 else 1
        return struck.sumOf { abs(it.interval.semitones - center) } + excess * EXCESS_COST + extraLines * LINE_COST
    }

    fun play(start: Beats, struck: List<PolyNote>) {
        held = held.filter { it.end > start } + struck
        notes.addAll(struck)
        if (struck.isNotEmpty()) center = (center + struck.map { it.interval.semitones }.average()) / 2
    }
}

/** The semitones a hand spans at ease, an octave. */
private const val REACH = 12

// what each choice costs, in semitones of moving a note away from its hand
private const val EXCESS_COST = 20.0
private const val LINE_COST = 4.0
private const val IDLE_COST = 5.0
