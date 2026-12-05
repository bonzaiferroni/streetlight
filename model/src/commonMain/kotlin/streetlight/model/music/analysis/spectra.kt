package streetlight.model.music.analysis

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * How a recording is cut into spectra: frames of [frameSize] samples, [hopSize] apart, shaped by a Hann window and
 * padded to [fftSize], a power of two.
 */
data class Framing(val frameSize: Int, val hopSize: Int, val fftSize: Int) {
    /** The [FrameTimeline] of the frames of a recording at [sampleRate]. */
    fun timelineOf(sampleRate: Int) = FrameTimeline(hopSize.toDouble() / sampleRate, frameSize / 2.0 / sampleRate)
}

/** When the frames of a recording sound: [hopSeconds] apart, the first centered [centerSeconds] in. */
data class FrameTimeline(val hopSeconds: Double, val centerSeconds: Double) {
    /** The seconds at the center of frame [index]. */
    fun secondsOf(index: Int) = centerSeconds + index * hopSeconds

    /** The frame centered nearest [seconds], which may lie outside the recording. */
    fun frameAt(seconds: Double) = ((seconds - centerSeconds) / hopSeconds).roundToInt()
}

/**
 * The magnitude spectrum of each frame of [samples] cut by [framing], from 0 hertz to below half the sample rate,
 * read one frame at a time so a long recording never holds them all.
 */
fun magnitudeSpectraOf(samples: FloatArray, framing: Framing): Sequence<DoubleArray> {
    val (frameSize, hopSize, fftSize) = framing
    val window = DoubleArray(frameSize) { 0.5 - 0.5 * cos(2 * PI * it / (frameSize - 1)) }
    val count = if (samples.size < frameSize) 0 else (samples.size - frameSize) / hopSize + 1
    val real = DoubleArray(fftSize)
    val imaginary = DoubleArray(fftSize)
    return (0 until count).asSequence().map { frame ->
        val start = frame * hopSize
        for (index in 0 until fftSize) {
            real[index] = if (index < frameSize) samples[start + index] * window[index] else 0.0
            imaginary[index] = 0.0
        }
        transformFourier(real, imaginary)
        DoubleArray(fftSize / 2) { sqrt(real[it] * real[it] + imaginary[it] * imaginary[it]) }
    }
}
