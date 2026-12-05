package streetlight.model.music.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The tone color of each of [frames], a recording's frames along [timeline]: the shape of its spectrum across
 * [MEL_BANDS] bands spaced as the ear hears pitch, as mel-frequency cepstral coefficients 1 through [COEFFICIENTS].
 * Loudness, coefficient 0, is left out, so a section reads alike played soft or loud.
 */
class Timbre(val frames: List<DoubleArray>, val timeline: FrameTimeline)

/** The [Timbre] of [samples] at [sampleRate]. */
fun timbreOf(samples: FloatArray, sampleRate: Int): Timbre {
    val bands = melBandsOf(TIMBRE_FRAMING.fftSize, sampleRate)
    val frames = magnitudeSpectraOf(samples, TIMBRE_FRAMING).map { spectrum ->
        val energies = DoubleArray(MEL_BANDS) { band ->
            var sum = 0.0
            for (share in bands[band]) sum += spectrum[share.bin] * spectrum[share.bin] * share.weight
            ln(sum + ENERGY_FLOOR)
        }
        cepstrumOf(energies)
    }
    return Timbre(frames.toList(), TIMBRE_FRAMING.timelineOf(sampleRate))
}

/** The [weight] a mel band gives the spectrum's [bin]. */
private class BinShare(val bin: Int, val weight: Double)

/** Each mel band as the bins of a spectrum of [fftSize] at [sampleRate] it gathers, by triangles that overlap by half. */
private fun melBandsOf(fftSize: Int, sampleRate: Int): List<List<BinShare>> {
    val mel = { hertz: Double -> 2595 * log10(1 + hertz / 700) }
    val hertzOf = { mels: Double -> 700 * (10.0.pow(mels / 2595) - 1) }
    val low = mel(LOW_HERTZ)
    val step = (mel(HIGH_HERTZ) - low) / (MEL_BANDS + 1)
    val points = DoubleArray(MEL_BANDS + 2) { hertzOf(low + it * step) }
    return (0 until MEL_BANDS).map { band ->
        val below = points[band]
        val center = points[band + 1]
        val above = points[band + 2]
        (0 until fftSize / 2).mapNotNull { bin ->
            val hertz = bin.toDouble() * sampleRate / fftSize
            val weight = max(0.0, min((hertz - below) / (center - below), (above - hertz) / (above - center)))
            if (weight > 0) BinShare(bin, weight) else null
        }
    }
}

/** Coefficients 1 through [COEFFICIENTS] of the orthonormal cosine transform of [energies]. */
private fun cepstrumOf(energies: DoubleArray): DoubleArray {
    val size = energies.size
    val scale = sqrt(2.0 / size)
    return DoubleArray(COEFFICIENTS) { index ->
        val coefficient = index + 1
        var sum = 0.0
        for (band in 0 until size) sum += energies[band] * cos(PI * coefficient * (2 * band + 1) / (2 * size))
        sum * scale
    }
}

private val TIMBRE_FRAMING = Framing(frameSize = 2048, hopSize = 480, fftSize = 4096)

private const val MEL_BANDS = 40
private const val COEFFICIENTS = 13
private const val LOW_HERTZ = 60.0
private const val HIGH_HERTZ = 8000.0
private const val ENERGY_FLOOR = 1e-6
