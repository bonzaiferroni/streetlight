package streetlight.model.music.analysis

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import streetlight.model.music.Meter
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log2

/**
 * A tempo of [bpm] in [meter] proposed for a recording, with the [certainty] from 0 to 1 that it is the one, the guesses
 * summing to 1.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class TempoGuess(val bpm: Double, @JsonNames("time") val meter: Meter, val certainty: Double)

/**
 * The tempos from [MIN_BPM] to [MAX_BPM] at which [curve] repeats most strongly across the beats of a bar, weighed
 * gently toward [CENTER_BPM], most certain first. Each meter weighs the beats its bars repeat at, so a tempo is guessed
 * once in each meter and the bar that fits best names the meter. Each guess is a peak of that strength across tempos,
 * so neighbors of one tempo count as one guess.
 */
fun tempoGuessesOf(curve: OnsetCurve): List<TempoGuess> {
    val mean = curve.strengths.average().takeIf { !it.isNaN() } ?: 0.0
    val strengths = DoubleArray(curve.strengths.size) { curve.strengths[it] - mean }
    val energy = correlationAt(strengths, 0.0)
    if (energy <= 0) return emptyList()
    val candidates = BAR_REPEATS.flatMap { (meter, beatCounts) ->
        val fits = (MIN_BPM..MAX_BPM).map { bpm ->
            val lag = 60.0 / bpm / curve.timeline.hopSeconds
            val repetition = beatCounts.sumOf { correlationAt(strengths, lag * it) } / (beatCounts.size * energy)
            val distance = log2(bpm / CENTER_BPM) / PRIOR_OCTAVES
            repetition * exp(-0.5 * distance * distance)
        }
        peaksOf(fits).map { peak -> Candidate(MIN_BPM + peak.index, meter, peak.fit) }
    }
    val best = candidates.maxOfOrNull { it.fit } ?: return emptyList()
    val weights = candidates.map { exp((it.fit - best) / CERTAINTY_TEMPERATURE) }
    val total = weights.sum()
    return candidates.zip(weights) { candidate, weight -> TempoGuess(candidate.bpm, candidate.meter, weight / total) }
        .sortedByDescending { it.certainty }
}

/** A tempo of [bpm] in [meter] with its [fit], before fits become certainties. */
private data class Candidate(val bpm: Double, val meter: Meter, val fit: Double)

/** A local maximum of fits at [index], refined between whole indices, with the [fit] there. */
private data class Peak(val index: Double, val fit: Double)

/**
 * The local maxima of [fits] with a neighbor on each side, each refined by a parabola through its neighbors. A
 * maximum at either end is the edge of the range rather than a tempo.
 */
private fun peaksOf(fits: List<Double>): List<Peak> = (1 until fits.size - 1).mapNotNull { index ->
    val before = fits[index - 1]
    val after = fits[index + 1]
    val at = fits[index]
    if (before >= at || after > at) return@mapNotNull null
    val denominator = before - 2 * at + after
    val shift = if (denominator == 0.0) 0.0 else 0.5 * (before - after) / denominator
    Peak(index + shift, at - 0.25 * (before - after) * shift)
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

// the counts of beats at which each meter's bars repeat: half a bar, a bar and two in 4/4, a bar, two and four in 3/4
private val BAR_REPEATS = mapOf(
    Meter(4, 4) to listOf(1, 2, 4, 8),
    Meter(3, 4) to listOf(1, 3, 6, 12),
)

private const val MIN_BPM = 40
private const val MAX_BPM = 240
private const val CENTER_BPM = 120.0

// the spread of the prior in octaves, gentle enough that half and double the center stay in reach
private const val PRIOR_OCTAVES = 0.75

// the spread of fit that makes one tempo e times as certain as another
private const val CERTAINTY_TEMPERATURE = 0.024
