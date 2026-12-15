package streetlight.model.music.sound

import streetlight.model.music.Dynamic
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the strike of a hammer on a string as a stack of partials, each a little sharp of its harmonic and fading
 * sooner the higher it is, sounded by up to three strings barely out of tune with one another. A [strike] below
 * mezzo-forte takes on the soft settings of this sound.
 */
internal fun HammerSound.renderHammer(midi: Int, strike: Double, seconds: Double, sampleRate: Int): FloatArray {
    val hertz = hertzOf(midi)
    val samples = FloatArray((seconds * sampleRate).roundToInt())
    val stretch = stiffness * STRETCH * 2.0.pow(max(midi - MIDDLE_C, -12) / 9.0)
    val softness = max(0.0, 1 - strike / Dynamic.MezzoForte.strike)
    val ring = sustainSeconds * softSustain.pow(softness) * 2.0.pow(-(midi - MIDDLE_C) / 14.0)
    // hammers grow harder toward the top
    val strikeHertz = hammerHertz * softHammer.pow(softness) * strikeScaleOf(strike) * 2.0.pow((midi - MIDDLE_C) / 36.0)
    val stringCents = stringCentsOf(midi, detuneCents * softDetune.pow(softness))

    // sound each partial on each string
    for (number in 1..MAX_PARTIALS) {
        val partialHertz = number * hertz * sqrt((1 + stretch * number * number) / (1 + stretch))
        if (partialHertz > min(sampleRate * 0.45, MAX_PARTIAL_HERTZ)) break
        val placeGain = abs(sin(number * PI * HAMMER_PLACE)) / sin(PI * HAMMER_PLACE)
        val amplitude = placeGain / number * exp(-(partialHertz - hertz) / strikeHertz) / stringCents.size
        if (amplitude < MIN_AMPLITUDE) continue
        val partialRing = ring / (1 + highsFade * (partialHertz - hertz) / 1000)
        stringCents.forEach { cents ->
            addPartial(samples, partialHertz * 2.0.pow(cents / 1200), amplitude, partialRing, sampleRate)
        }
    }

    // the felt gives, so the note blooms rather than snaps
    val bloom = min((bloomSeconds * sampleRate).roundToInt(), samples.size)
    for (index in 0 until bloom) samples[index] = (samples[index] * (0.5 - 0.5 * cos(PI * index / bloom))).toFloat()

    addKnock(samples, midi, strike, sampleRate)
    return samples
}

/**
 * Adds a partial at [hertz] to [samples], starting at [amplitude] and gone after [ring] seconds. It falls quickly at
 * first, then lingers, and stops once it cannot be heard.
 */
private fun addPartial(samples: FloatArray, hertz: Double, amplitude: Double, ring: Double, sampleRate: Int) {
    val fastFall = exp(-SILENCE_NEPERS / (ring * FAST_RING * sampleRate))
    val slowFall = exp(-SILENCE_NEPERS / (ring * sampleRate))
    var fast = amplitude * FAST_SHARE
    var slow = amplitude * (1 - FAST_SHARE)

    // each sample of a sine follows from the two before it
    val angle = 2 * PI * hertz / sampleRate
    val turn = 2 * cos(angle)
    var last = -sin(angle)
    var current = 0.0
    for (index in samples.indices) {
        if (slow < MIN_LEVEL) break
        samples[index] = (samples[index] + current * (fast + slow)).toFloat()
        val next = turn * current - last
        last = current
        current = next
        fast *= fastFall
        slow *= slowFall
    }
}

/** Adds the thump of the key and hammer to [samples]. */
private fun HammerSound.addKnock(samples: FloatArray, midi: Int, strike: Double, sampleRate: Int) {
    val noise = RepeatableNoise(midi)
    val thump = FloatArray((KNOCK_SECONDS * sampleRate).roundToInt()) { index ->
        (noise.next() * exp(-index / (KNOCK_FALL_SECONDS * sampleRate))).toFloat()
    }
    repeat(2) { softenSamples(thump, KNOCK_HERTZ, sampleRate) }
    val gain = knock * strikeScaleOf(strike)
    for (index in 0 until min(thump.size, samples.size)) samples[index] = (samples[index] + thump[index] * gain).toFloat()
}

/**
 * How far each string of the note [midi] is tuned from its pitch, in cents, for strings about [detuneCents] apart: one
 * low down, then two, then three.
 */
private fun stringCentsOf(midi: Int, detuneCents: Double) = when {
    midi < 36 -> listOf(0.0)
    midi < 48 -> listOf(-0.5 * detuneCents, 0.5 * detuneCents)
    else -> listOf(0.0, detuneCents, -0.7 * detuneCents)
}

private const val MIDDLE_C = 60

/** How much a string of middle C stretches its partials at a stiffness of 1. */
private const val STRETCH = 0.0004

/** Where the hammer lands, a share of the string's length. */
private const val HAMMER_PLACE = 1.0 / 8
private const val MAX_PARTIALS = 40
private const val MAX_PARTIAL_HERTZ = 12_000.0
private const val MIN_AMPLITUDE = 0.0003

/** The level a partial stops at, 80 dB down. */
private const val MIN_LEVEL = 0.0001

/** The natural log of the 60 dB a sound falls as it rings out. */
private const val SILENCE_NEPERS = 6.9

/** The share of a partial that falls fast, and how long it rings beside the rest. */
private const val FAST_SHARE = 0.65
private const val FAST_RING = 0.4

private const val KNOCK_SECONDS = 0.12
private const val KNOCK_FALL_SECONDS = 0.02
private const val KNOCK_HERTZ = 350.0
