package streetlight.model.music.analysis

import kotlin.math.ceil
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.sqrt

/** The onset strength of a recording in frames along [timeline]: how sharply its spectrum rises into each frame. */
class OnsetCurve(val strengths: DoubleArray, val timeline: FrameTimeline) {
    /**
     * The seconds of each onset: a frame whose strength peaks above the half second around it by more than
     * [ONSET_SPREADS] of that rise's spread.
     */
    fun onsetSeconds(): List<Double> {
        val width = maxOf(1, (ONSET_WINDOW_SECONDS / timeline.hopSeconds).toInt())
        val means = runningMeanOf(strengths, width)
        val rises = DoubleArray(strengths.size) { strengths[it] - means[it] }
        val mean = rises.average()
        val spread = sqrt(rises.sumOf { (it - mean) * (it - mean) } / rises.size)
        return (1 until rises.size - 1)
            .filter { rises[it] > rises[it - 1] && rises[it] >= rises[it + 1] && rises[it] > ONSET_SPREADS * spread }
            .map { timeline.secondsOf(it) }
    }
}

/**
 * The [OnsetCurve] of [samples] at [sampleRate]: each frame's rise over the frame before, summed across its spectrum
 * below [belowHertz] compressed by a logarithm so soft strums count beside loud ones.
 */
fun onsetCurveOf(samples: FloatArray, sampleRate: Int, belowHertz: Double = Double.POSITIVE_INFINITY): OnsetCurve {
    val bins = minOf(ONSET_FRAMING.fftSize / 2, ceil(belowHertz * ONSET_FRAMING.fftSize / sampleRate).toInt())
    var last: DoubleArray? = null
    val strengths = magnitudeSpectraOf(samples, ONSET_FRAMING).map { spectrum ->
        val compressed = DoubleArray(bins) { ln1p(COMPRESSION * spectrum[it]) }
        val rise = last?.let { before -> compressed.indices.sumOf { max(compressed[it] - before[it], 0.0) } } ?: 0.0
        last = compressed
        rise
    }
    return OnsetCurve(strengths.toList().toDoubleArray(), ONSET_FRAMING.timelineOf(sampleRate))
}

// about 10 ms between frames, each long enough to tell a strum from the ring before it
private val ONSET_FRAMING = Framing(frameSize = 2048, hopSize = 480, fftSize = 4096)

private const val COMPRESSION = 100.0
private const val ONSET_WINDOW_SECONDS = 0.5
private const val ONSET_SPREADS = 1.0
