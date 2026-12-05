package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Mode
import kotlin.math.exp
import kotlin.math.sqrt

/** A [key] proposed for a recording, with the [certainty] from 0 to 1 that it is the one, the guesses summing to 1. */
@Serializable
data class KeyGuess(val key: Key, val certainty: Double)

/**
 * The Albrecht–Shanahan key profiles, drawn from a corpus of common-practice music: how often each pitch class,
 * counted from the tonic, sounds in a key.
 */
object KeyProfiles {
    val major = doubleArrayOf(0.238, 0.006, 0.111, 0.006, 0.137, 0.094, 0.016, 0.214, 0.009, 0.080, 0.008, 0.081)
    val minor = doubleArrayOf(0.220, 0.006, 0.104, 0.123, 0.019, 0.103, 0.012, 0.214, 0.062, 0.022, 0.061, 0.052)
}

/**
 * The 24 major and minor keys, most certain first, by how well [chroma], the energy of a recording in each pitch class
 * from C, fits each key's profile. A chroma of recognized chords, from [recognizedChromaOf], fits most surely.
 */
fun keyGuessesOf(chroma: DoubleArray): List<KeyGuess> {
    val profiles = listOf(Mode.Major to KeyProfiles.major, Mode.Minor to KeyProfiles.minor)
    val fits = (0 until PITCH_CLASSES).flatMap { tonic ->
        profiles.map { (mode, profile) ->
            Key(Chroma.of(tonic), mode) to correlationOf(chroma) { profile[(it - tonic).mod(PITCH_CLASSES)] }
        }
    }
    val weights = fits.map { (_, fit) -> exp(fit / CERTAINTY_TEMPERATURE) }
    val total = weights.sum()
    return fits.zip(weights) { (key, _), weight -> KeyGuess(key, weight / total) }
        .sortedByDescending { it.certainty }
}

/** The Pearson correlation of [values] with the value [other] gives at each of their indices. */
private fun correlationOf(values: DoubleArray, other: (Int) -> Double): Double {
    val others = DoubleArray(values.size, other)
    val mean = values.average()
    val otherMean = others.average()
    var covariance = 0.0
    var variance = 0.0
    var otherVariance = 0.0
    for (index in values.indices) {
        val deviation = values[index] - mean
        val otherDeviation = others[index] - otherMean
        covariance += deviation * otherDeviation
        variance += deviation * deviation
        otherVariance += otherDeviation * otherDeviation
    }
    return if (variance == 0.0 || otherVariance == 0.0) 0.0 else covariance / sqrt(variance * otherVariance)
}

// the spread of correlation that makes one key e times as certain as another
private const val CERTAINTY_TEMPERATURE = 0.105
