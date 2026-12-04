package streetlight.model.music.analysis

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log2

/** A tempo of [bpm] proposed for a recording, with the [certainty] from 0 to 1 that it is the one, the guesses summing to 1. */
data class TempoGuess(val bpm: Int, val certainty: Double)

/**
 * The whole tempos from [MIN_BPM] to [MAX_BPM], most certain first, by how strongly [fluxes], the onset strength of a
 * recording in frames [hopSeconds] apart, repeats at each tempo's beat, weighed gently toward [CENTER_BPM].
 */
fun tempoGuessesOf(fluxes: List<Double>, hopSeconds: Double): List<TempoGuess> {
    val mean = fluxes.average().takeIf { !it.isNaN() } ?: 0.0
    val strengths = DoubleArray(fluxes.size) { fluxes[it] - mean }
    val energy = correlationAt(strengths, 0.0)
    val fits = (MIN_BPM..MAX_BPM).map { bpm ->
        val lag = 60.0 / bpm / hopSeconds
        val repetition = if (energy > 0) correlationAt(strengths, lag) / energy else 0.0
        val distance = log2(bpm / CENTER_BPM) / PRIOR_OCTAVES
        bpm to repetition * exp(-0.5 * distance * distance)
    }
    val weights = fits.map { (_, fit) -> exp(fit / CERTAINTY_TEMPERATURE) }
    val total = weights.sum()
    return fits.zip(weights) { (bpm, _), weight -> TempoGuess(bpm, weight / total) }
        .sortedByDescending { it.certainty }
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

private const val MIN_BPM = 50
private const val MAX_BPM = 200
private const val CENTER_BPM = 120.0

// the spread of the prior in octaves, gentle enough that half and double the center stay in reach
private const val PRIOR_OCTAVES = 1.0

// the spread of fit that makes one tempo e times as certain as another
private const val CERTAINTY_TEMPERATURE = 0.05
