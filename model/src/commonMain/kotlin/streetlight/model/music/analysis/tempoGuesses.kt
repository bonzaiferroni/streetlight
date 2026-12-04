package streetlight.model.music.analysis

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log2

/** A tempo of [bpm] proposed for a recording, with the [certainty] from 0 to 1 that it is the one, the guesses summing to 1. */
data class TempoGuess(val bpm: Double, val certainty: Double)

/**
 * The tempos from [MIN_BPM] to [MAX_BPM] at which [fluxes], the onset strength of a recording in frames [hopSeconds]
 * apart, repeats most strongly at the beat and across the bar, weighed gently toward [CENTER_BPM], most certain first. Each is a peak of
 * that strength across tempos, so neighbors of one tempo count as one guess.
 */
fun tempoGuessesOf(fluxes: List<Double>, hopSeconds: Double): List<TempoGuess> {
    val mean = fluxes.average().takeIf { !it.isNaN() } ?: 0.0
    val strengths = DoubleArray(fluxes.size) { fluxes[it] - mean }
    val energy = correlationAt(strengths, 0.0)
    val fits = (MIN_BPM..MAX_BPM).map { bpm ->
        val lag = 60.0 / bpm / hopSeconds
        // a true beat repeats across the bar as well, where a stray period rarely does
        val repetition = if (energy > 0) {
            BAR_WEIGHTS.entries.sumOf { (beats, weight) -> correlationAt(strengths, lag * beats) * weight } /
                (BAR_WEIGHTS.values.sum() * energy)
        } else 0.0
        val distance = log2(bpm / CENTER_BPM) / PRIOR_OCTAVES
        repetition * exp(-0.5 * distance * distance)
    }
    val peaks = peaksOf(fits)
    val weights = peaks.map { (_, fit) -> exp(fit / CERTAINTY_TEMPERATURE) }
    val total = weights.sum()
    return peaks.zip(weights) { (index, _), weight -> TempoGuess(MIN_BPM + index, weight / total) }
        .sortedByDescending { it.certainty }
}

/**
 * The local maxima of [fits], each as its index refined between whole indices by a parabola through its neighbors,
 * with the fit at that refined index.
 */
private fun peaksOf(fits: List<Double>): List<Pair<Double, Double>> = fits.indices.mapNotNull { index ->
    val before = fits.getOrNull(index - 1)
    val after = fits.getOrNull(index + 1)
    val at = fits[index]
    if ((before != null && before >= at) || (after != null && after > at)) return@mapNotNull null
    if (before == null || after == null) return@mapNotNull index.toDouble() to at
    val denominator = before - 2 * at + after
    val shift = if (denominator == 0.0) 0.0 else 0.5 * (before - after) / denominator
    index + shift to at - 0.25 * (before - after) * shift
}

/** The mean product of [values] with themselves [lag] frames later, reading between frames by a straight line. */
private fun correlationAt(values: DoubleArray, lag: Double): Double {
    val whole = floor(lag).toInt()
    val share = lag - whole
    val count = values.size - whole - 1
    if (count <= 0) return 0.0
    var sum = 0.0
    for (index in 0 until count) {
        val later = values[index + whole] * (1 - share) + values[index + whole + 1] * share
        sum += values[index] * later
    }
    return sum / count
}

// the weight of the repetition at each count of beats, one beat counting most
private val BAR_WEIGHTS = mapOf(1 to 1.0, 2 to 0.5, 4 to 0.25)

private const val MIN_BPM = 50
private const val MAX_BPM = 200
private const val CENTER_BPM = 120.0

// the spread of the prior in octaves, gentle enough that half and double the center stay in reach
private const val PRIOR_OCTAVES = 1.0

// the spread of fit that makes one tempo e times as certain as another
private const val CERTAINTY_TEMPERATURE = 0.05
