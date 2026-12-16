package streetlight.model.music.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Renders the note [midi] as this sound, struck at [strike] from 0 to 1 and left to ring for [seconds], as samples at
 * [sampleRate]. Every note starts about as loud as any other, and letting it go is left to its player.
 */
fun RingingSound.renderNote(midi: Int, strike: Double, seconds: Double, sampleRate: Int): FloatArray {
    val samples = when (this) {
        is StringSound -> renderString(midi, strike, seconds, sampleRate)
        is HammerSound -> renderHammer(midi, strike, seconds, sampleRate)
    }
    levelSamples(samples, sampleRate)
    return samples
}

/** The frequency of [midi] in hertz. */
internal fun hertzOf(midi: Int) = 440 * 2.0.pow((midi - 69) / 12.0)

/** How much brighter or duller a sound is for a [strike] from 0 to 1, 1 at a moderate one. */
internal fun strikeScaleOf(strike: Double) = 0.4 + strike

/** Noise from -1 to 1 that repeats for the same [seed], so a note sounds the same each time it is rendered. */
internal class RepeatableNoise(seed: Int) {
    private var state = (seed * NOISE_SPREAD).takeIf { it != 0 } ?: 1

    fun next(): Double {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        val unsigned = if (state < 0) state + NOISE_RANGE else state.toDouble()
        return unsigned / (NOISE_RANGE / 2) - 1
    }
}

/** Softens [samples] above [hertz], in place. */
internal fun softenSamples(samples: FloatArray, hertz: Double, sampleRate: Int) {
    val keep = exp(-2 * PI * hertz / sampleRate)
    var held = 0.0
    for (index in samples.indices) {
        held = (1 - keep) * samples[index] + keep * held
        samples[index] = held.toFloat()
    }
}

/** Swells [samples] from silence over their first [seconds], in place. */
internal fun bloomSamples(samples: FloatArray, seconds: Double, sampleRate: Int) {
    val bloom = min((seconds * sampleRate).roundToInt(), samples.size)
    for (index in 0 until bloom) samples[index] = (samples[index] * (0.5 - 0.5 * cos(PI * index / bloom))).toFloat()
}

/** Scales [samples] in place to a set loudness over their first moments, short of clipping. */
private fun levelSamples(samples: FloatArray, sampleRate: Int) {
    val count = min(samples.size, (LEVEL_SECONDS * sampleRate).roundToInt())
    var sum = 0.0
    var peak = 0.0
    for (index in 0 until count) {
        val sample = samples[index].toDouble()
        sum += sample * sample
        peak = maxOf(peak, abs(sample))
    }
    if (peak == 0.0) return
    val scale = min(LEVEL / sqrt(sum / count), 1 / peak)
    for (index in samples.indices) samples[index] = (samples[index] * scale).toFloat()
}

private const val LEVEL = 0.2
private const val LEVEL_SECONDS = 0.25

/** An odd number that scatters neighboring seeds, 2654435761 as a signed integer. */
private const val NOISE_SPREAD = -1640531535
private const val NOISE_RANGE = 4294967296.0
