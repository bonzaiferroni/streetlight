package streetlight.web.model

import streetlight.model.music.analysis.transformFourier
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A pitch reading of a frame of a capture, centered [seconds] into it: its pitch in [hertz], or `null` when unvoiced,
 * how periodic it is as [confidence] from 0 to 1, and its loudness as [rms].
 */
data class PitchFrame(
    val seconds: Double,
    val hertz: Double?,
    val confidence: Double,
    val rms: Double,
)

/**
 * Reads the pitch, the chroma and the attacks of a single voice or instrument from the blocks of a capture at
 * [sampleRate] as they arrive: a [PitchFrame] for each hop into [frames], its pitch by YIN, its chroma for [chromaOf],
 * and the seconds of each attack into [onsets] by spectral flux.
 */
class MusicAnalyzer(
    private val sampleRate: Int,
) : BlockSink {
    val frames: List<PitchFrame>
        field = mutableListOf<PitchFrame>()
    val onsets: List<Double>
        field = mutableListOf<Double>()

    // the rise of the spectrum into each frame, its onset strength, one for each of frames
    private val fluxes = mutableListOf<Double>()

    /** The seconds between the starts of two frames. */
    val hopSeconds get() = HOP_SIZE.toDouble() / sampleRate

    /**
     * The rms the loudest [LOUD_SHARE] of the frames so far reach, the take's own measure of playing out, read again
     * once [LOUD_REFRESH_FRAMES] more frames arrive.
     */
    val loudRms: Double get() {
        if (loudCount == 0 || frames.size - loudCount >= LOUD_REFRESH_FRAMES) {
            val sorted = frames.map { it.rms }.sorted()
            loudRmsRead = sorted.getOrNull((sorted.size * (1 - LOUD_SHARE)).toInt()) ?: 0.0
            loudCount = frames.size
        }
        return loudRmsRead
    }
    private var loudRmsRead = 0.0
    private var loudCount = 0

    private val buffer = FloatArray(FRAME_SIZE)
    private var filled = 0
    private var frameIndex = 0

    private val minLag = sampleRate / MAX_HERTZ
    private val maxLag = minOf(sampleRate / MIN_HERTZ, FRAME_SIZE - WINDOW_SIZE)

    // the semitone of each bin of the spectrum on the MIDI scale, NaN outside the range chroma reads
    private val semitoneOfBin = DoubleArray(FFT_SIZE / 2) { bin ->
        val hertz = bin.toDouble() * sampleRate / FFT_SIZE
        if (hertz < MIN_CHROMA_HERTZ || hertz > MAX_CHROMA_HERTZ) Double.NaN else 69 + 12 * log2(hertz / 440)
    }

    // the running sum of each frame's chroma, one ahead of the frames, so an average over any span is two reads
    private val chromaSums = mutableListOf(DoubleArray(PITCH_CLASSES))
    private val loudChroma = DoubleArray(PITCH_CLASSES)
    private var lastSpectrum: DoubleArray? = null

    override fun add(block: Array<FloatArray>) {
        val samples = block.firstOrNull() ?: return
        for (sample in samples) {
            buffer[filled++] = sample
            if (filled == FRAME_SIZE) {
                readFrame()
                buffer.copyInto(buffer, 0, HOP_SIZE, FRAME_SIZE)
                filled = FRAME_SIZE - HOP_SIZE
            }
        }
    }

    private fun readFrame() {
        val seconds = (frameIndex * HOP_SIZE + FRAME_SIZE / 2).toDouble() / sampleRate
        val real = DoubleArray(FFT_SIZE) { if (it < FRAME_SIZE) buffer[it].toDouble() else 0.0 }
        val imaginary = DoubleArray(FFT_SIZE)
        transformFourier(real, imaginary)
        val spectrum = DoubleArray(FFT_SIZE / 2) { sqrt(real[it] * real[it] + imaginary[it] * imaginary[it]) }
        val frame = pitchFrameOf(seconds, real, imaginary)
        frames.add(frame)
        val chroma = chromaOf(spectrum)
        val fundamentalChroma = chromaOf(fundamentalsOf(spectrum))
        for (pitchClass in chroma.indices) loudChroma[pitchClass] += fundamentalChroma[pitchClass] * frame.rms
        val sums = chromaSums.last()
        chromaSums.add(DoubleArray(PITCH_CLASSES) { sums[it] + chroma[it] })
        readOnset(seconds, spectrum)
        frameIndex++
    }

    /**
     * The energy of frame [index] in each pitch class from C, averaged over [CHROMA_SECONDS] around it so the attack of
     * a strum washes out, of unit length.
     */
    fun chromaOf(index: Int): DoubleArray {
        val half = (CHROMA_SECONDS / 2 / hopSeconds).roundToInt()
        val from = maxOf(0, index - half)
        val to = minOf(frames.size, index + half + 1)
        return unitOf(DoubleArray(PITCH_CLASSES) { chromaSums[to][it] - chromaSums[from][it] })
    }

    /**
     * The chroma of the whole capture so far, its harmonics thinned so each note counts as its pitch rather than also as
     * the fifth and third above it, each frame weighted by its loudness, of unit length.
     */
    val clipChroma: DoubleArray get() = unitOf(loudChroma.copyOf())

    /** The YIN reading of the frame, from its spectrum [real] and [imaginary]. */
    private fun pitchFrameOf(seconds: Double, real: DoubleArray, imaginary: DoubleArray): PitchFrame {
        // the window's correlation with the frame at each lag, as the window's spectrum against the frame's
        val windowReal = DoubleArray(FFT_SIZE) { if (it < WINDOW_SIZE) buffer[it].toDouble() else 0.0 }
        val windowImaginary = DoubleArray(FFT_SIZE)
        transformFourier(windowReal, windowImaginary)
        for (index in 0 until FFT_SIZE) {
            val r = windowReal[index] * real[index] + windowImaginary[index] * imaginary[index]
            val i = windowReal[index] * imaginary[index] - windowImaginary[index] * real[index]
            windowReal[index] = r
            windowImaginary[index] = i
        }
        transformFourier(windowReal, windowImaginary, inverse = true)

        val squares = DoubleArray(FRAME_SIZE + 1)
        for (index in 0 until FRAME_SIZE) squares[index + 1] = squares[index] + buffer[index] * buffer[index]
        val windowEnergy = squares[WINDOW_SIZE]
        val rms = sqrt(squares[FRAME_SIZE] / FRAME_SIZE)

        // the cumulative mean normalized difference, which dips toward 0 at the period
        val normalized = DoubleArray(maxLag + 1)
        normalized[0] = 1.0
        var runningSum = 0.0
        for (lag in 1..maxLag) {
            val correlation = windowReal[lag] / FFT_SIZE
            val difference = windowEnergy + (squares[lag + WINDOW_SIZE] - squares[lag]) - 2 * correlation
            runningSum += difference
            normalized[lag] = if (runningSum > 0) difference * lag / runningSum else 1.0
        }

        var lag = (minLag..maxLag).firstOrNull { normalized[it] < YIN_THRESHOLD }
            ?: return PitchFrame(seconds, null, (1 - (minLag..maxLag).minOf { normalized[it] }).coerceIn(0.0, 1.0), rms)
        // follow the dip down to its bottom
        while (lag < maxLag && normalized[lag + 1] < normalized[lag]) lag++
        val period = lag + parabolicShiftOf(normalized, lag)
        return PitchFrame(seconds, sampleRate / period, 1 - normalized[lag], rms)
    }

    /**
     * The energy of the magnitude [spectrum] in each pitch class, of unit length, each bin shared between the two
     * semitones it falls between by how near it sits to each.
     */
    private fun chromaOf(spectrum: DoubleArray): DoubleArray {
        val chroma = DoubleArray(PITCH_CLASSES)
        for (bin in spectrum.indices) {
            val semitone = semitoneOfBin[bin]
            if (semitone.isNaN()) continue
            val below = floor(semitone)
            val share = semitone - below
            chroma[below.toInt().mod(PITCH_CLASSES)] += spectrum[bin] * (1 - share)
            chroma[(below.toInt() + 1).mod(PITCH_CLASSES)] += spectrum[bin] * share
        }
        return unitOf(chroma)
    }

    /**
     * The magnitude [spectrum] with the harmonics of each bin thinned: from the lowest bin up, each takes from the bins
     * at its whole multiples the share a harmonic of that number usually carries.
     */
    private fun fundamentalsOf(spectrum: DoubleArray): DoubleArray {
        val residual = spectrum.copyOf()
        for (bin in 1 until residual.size) {
            val energy = residual[bin]
            if (energy <= 0) continue
            for (harmonic in 2..THINNED_HARMONICS) {
                val at = bin * harmonic
                if (at >= residual.size) break
                residual[at] = max(0.0, residual[at] - energy * HARMONIC_SHARE / harmonic)
            }
        }
        return residual
    }

    /** Notes an attack where the rise of the magnitude [spectrum] peaks above the flux of the frames before it. */
    private fun readOnset(seconds: Double, spectrum: DoubleArray) {
        val flux = lastSpectrum?.let { last -> spectrum.indices.sumOf { max(spectrum[it] - last[it], 0.0) } } ?: 0.0
        lastSpectrum = spectrum
        fluxes.add(flux)

        // the frame before this one is an attack when it peaks above the mean of those before it
        val count = fluxes.size
        if (count < 3) return
        val peak = fluxes[count - 2]
        val recent = fluxes.subList(maxOf(0, count - 2 - ONSET_HISTORY), count - 2)
        val threshold = recent.average().takeIf { !it.isNaN() }?.let { it * ONSET_RATIO } ?: return
        if (peak > fluxes[count - 3] && peak >= fluxes[count - 1] && peak > threshold) {
            onsets.add(seconds - hopSeconds)
        }
    }
}

/** [values] scaled to unit length, in place, unless all are 0. */
private fun unitOf(values: DoubleArray): DoubleArray {
    val length = sqrt(values.sumOf { it * it })
    if (length > 0) for (index in values.indices) values[index] /= length
    return values
}

/** The shift from [lag] to the true dip of [values], found by fitting a parabola through its neighbours. */
private fun parabolicShiftOf(values: DoubleArray, lag: Int): Double {
    if (lag <= 0 || lag >= values.size - 1) return 0.0
    val before = values[lag - 1]
    val at = values[lag]
    val after = values[lag + 1]
    val denominator = before - 2 * at + after
    return if (abs(denominator) < 1e-12) 0.0 else 0.5 * (before - after) / denominator
}

private const val FRAME_SIZE = 2048
private const val WINDOW_SIZE = FRAME_SIZE / 2
private const val FFT_SIZE = FRAME_SIZE * 2
private const val HOP_SIZE = 480

// the range of a singing voice
private const val MIN_HERTZ = 60
private const val MAX_HERTZ = 1100

private const val YIN_THRESHOLD = 0.15
// below, a bin grows wider than a semitone, shared between two; above, little but overtones and noise
private const val MIN_CHROMA_HERTZ = 150.0
private const val MAX_CHROMA_HERTZ = 4000.0
private const val PITCH_CLASSES = 12

// the harmonics thinned from each bin, the third and fifth being those that lean a chroma off its key
private const val THINNED_HARMONICS = 5

// the share of a bin's energy its harmonic of number n is taken to carry, divided by n
private const val HARMONIC_SHARE = 0.8
// the share of a take's frames that count as playing out
private const val LOUD_SHARE = 0.1
// about a second of frames
private const val LOUD_REFRESH_FRAMES = 100
// longer than a strum's attack, shorter than a chord
private const val CHROMA_SECONDS = 0.15
private const val ONSET_HISTORY = 10
private const val ONSET_RATIO = 1.5
