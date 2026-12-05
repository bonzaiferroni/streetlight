package streetlight.model.music.analysis

import kotlin.math.ln1p
import kotlin.math.max

/** The onset strength of a recording in frames along [timeline]: how sharply its spectrum rises into each frame. */
class OnsetCurve(val strengths: DoubleArray, val timeline: FrameTimeline)

/**
 * The [OnsetCurve] of [samples] at [sampleRate]: each frame's rise over the frame before, summed across its spectrum
 * compressed by a logarithm so soft strums count beside loud ones.
 */
fun onsetCurveOf(samples: FloatArray, sampleRate: Int): OnsetCurve {
    var last: DoubleArray? = null
    val strengths = magnitudeSpectraOf(samples, ONSET_FRAMING).map { spectrum ->
        val compressed = DoubleArray(spectrum.size) { ln1p(COMPRESSION * spectrum[it]) }
        val rise = last?.let { before -> compressed.indices.sumOf { max(compressed[it] - before[it], 0.0) } } ?: 0.0
        last = compressed
        rise
    }
    return OnsetCurve(strengths.toList().toDoubleArray(), ONSET_FRAMING.timelineOf(sampleRate))
}

// about 10 ms between frames, each long enough to tell a strum from the ring before it
private val ONSET_FRAMING = Framing(frameSize = 2048, hopSize = 480, fftSize = 4096)

private const val COMPRESSION = 100.0
