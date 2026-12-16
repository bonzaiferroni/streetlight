package streetlight.model.music.sound

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the pluck of a string as an extended Karplus-Strong loop: a burst one period long goes round a delay of one
 * period, losing a little of its highs each time.
 */
internal fun StringSound.renderString(midi: Int, strike: Double, seconds: Double, sampleRate: Int): FloatArray {
    val hertz = hertzOf(midi)
    val period = sampleRate / hertz
    val angle = 2 * PI / period
    val samples = FloatArray((seconds * sampleRate).roundToInt())
    val burst = renderPick(midi, strike, period, sampleRate)

    // find the filter that rings the fundamental and the highs as long as they should
    val highHertz = max(HIGH_HERTZ, hertz * 3)
    val highAngle = 2 * PI * highHertz / sampleRate
    val ringScale = sqrt(RING_HERTZ / hertz)
    val ring = sustainSeconds * ringScale
    val highRing = min(highsSeconds * ringScale, ring * 0.95)
    val wantedRatio = 10.0.pow(-3 / hertz * (1 / highRing - 1 / ring))
    var lowDamp = 0.0
    var highDamp = MAX_DAMP
    repeat(DAMP_STEPS) {
        val middle = (lowDamp + highDamp) / 2
        if (dampedGainOf(highAngle, middle) / dampedGainOf(angle, middle) > wantedRatio) lowDamp = middle
        else highDamp = middle
    }
    val damp = (lowDamp + highDamp) / 2
    val gain = min(10.0.pow(-3 / (hertz * ring)) / dampedGainOf(angle, damp), MAX_GAIN)

    // keep the string in tune: the filter takes part of the period, and an all-pass makes the fraction of a sample left
    val left = period - atan2(damp * sin(angle), 1 - damp * cos(angle)) / angle
    val delay = floor(left - 0.1).toInt()
    val fraction = left - delay
    val tune = sin((1 - fraction) * angle / 2) / sin((1 + fraction) * angle / 2)

    // ring
    var damped = 0.0
    var tuned = 0.0
    for (index in samples.indices) {
        val returned = if (index >= delay) samples[index - delay].toDouble() else 0.0
        val lastDamped = damped
        damped = (1 - damp) * gain * returned + damp * damped
        tuned = tune * damped + lastDamped - tune * tuned
        samples[index] = (if (index < burst.size) tuned + burst[index] else tuned).toFloat()
    }
    val bodied = if (body > 0) addBody(samples, body, sampleRate) else samples
    bloomSamples(bodied, bloomSeconds, sampleRate)
    return bodied
}

/** Renders the pick: a pulse with some noise, softened, then notched by where along the string it lands. */
private fun StringSound.renderPick(midi: Int, strike: Double, period: Double, sampleRate: Int): FloatArray {
    val noise = RepeatableNoise(midi)
    val burst = FloatArray(ceil(period * 2).toInt() + PICK_TAIL)
    for (index in 0 until ceil(period).toInt()) burst[index] = (pickNoise * noise.next()).toFloat()
    burst[0] = (burst[0] + (1 - pickNoise) * sqrt(period / 3)).toFloat()
    val softHertz = pickHertz * strikeScaleOf(strike)
    repeat(2) { softenSamples(burst, softHertz, sampleRate) }
    val notch = max(1, (pickPlace * period).roundToInt())
    for (index in burst.lastIndex downTo notch) burst[index] -= burst[index - notch]
    return burst
}

/** The gain at [angle], in radians a sample, of a one-pole filter that keeps [damp] of its last sample. */
private fun dampedGainOf(angle: Double, damp: Double) = (1 - damp) / sqrt(1 - 2 * damp * cos(angle) + damp * damp)

/** Adds [amount] of the resonances of a guitar's body to [samples]. */
private fun addBody(samples: FloatArray, amount: Double, sampleRate: Int): FloatArray {
    val bodied = samples.copyOf()
    BodyResonance.entries.forEach { resonance ->
        val angle = 2 * PI * resonance.hertz / sampleRate
        val alpha = sin(angle) / (2 * resonance.sharpness)
        val inputGain = alpha / (1 + alpha)
        val firstGain = 2 * cos(angle) / (1 + alpha)
        val secondGain = (1 - alpha) / (1 + alpha)
        var lastInput = 0.0
        var earlierInput = 0.0
        var lastOutput = 0.0
        var earlierOutput = 0.0
        for (index in samples.indices) {
            val input = samples[index].toDouble()
            val output = inputGain * (input - earlierInput) + firstGain * lastOutput - secondGain * earlierOutput
            earlierInput = lastInput
            lastInput = input
            earlierOutput = lastOutput
            lastOutput = output
            bodied[index] = (bodied[index] + amount * output).toFloat()
        }
    }
    return bodied
}

/** The parts of a guitar's body that ring, each at [hertz] and more narrowly for a greater [sharpness]. */
private enum class BodyResonance(val hertz: Double, val sharpness: Double) {
    Air(102.0, 8.0),
    Top(205.0, 10.0),
    Back(390.0, 7.0),
}

/** The pitch a sound's sustain is given at. */
private const val RING_HERTZ = 220.0

/** The lowest pitch counted as a string's highs. */
private const val HIGH_HERTZ = 3000.0
private const val MAX_DAMP = 0.98
private const val DAMP_STEPS = 40

/** The most of itself a string may keep each time round, short of ringing forever. */
private const val MAX_GAIN = 0.99999

/** The samples left after a pick for its softening to fade. */
private const val PICK_TAIL = 64
