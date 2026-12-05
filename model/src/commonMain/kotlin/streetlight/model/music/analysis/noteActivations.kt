package streetlight.model.music.analysis

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * How strongly each note of [NOTES] sounds in each of [frames], a recording's frames [hopSeconds] apart, after Mauch
 * and Dixon's NNLS chroma: each frame's spectrum explained as a sum of notes whose harmonics fade one after another,
 * so a note's overtones count toward the note rather than toward the pitches they fall on.
 */
class NoteActivations(val frames: List<DoubleArray>, val hopSeconds: Double) {
    /** Each frame's energy in each pitch class from C, summed over the notes of [notes]. */
    fun chromaFrames(notes: IntRange = NOTES): List<DoubleArray> = frames.map { frame ->
        DoubleArray(PITCH_CLASSES).also { chroma ->
            NOTES.forEachIndexed { index, note -> if (note in notes) chroma[note % PITCH_CLASSES] += frame[index] }
        }
    }

    companion object {
        /** The notes weighed, by midi number: E2 through E6, a guitar's range with a voice inside it. */
        val NOTES = 40..88
    }
}

/** The [NoteActivations] of [samples] at [sampleRate]. */
fun noteActivationsOf(samples: FloatArray, sampleRate: Int): NoteActivations {
    val binHertz = sampleRate.toDouble() / NOTE_FRAMING.fftSize
    val solver = NonNegativeLeastSquares(noteTemplates())
    val frames = magnitudeSpectraOf(samples, NOTE_FRAMING)
        .map { spectrum -> solver.solve(whitened(logSpectrumOf(spectrum, binHertz))) }
        .toList()
    return NoteActivations(frames, NOTE_FRAMING.hopSeconds(sampleRate))
}

/** The midi pitch of each bin of the log-frequency spectrum, [BINS_PER_SEMITONE] to a semitone. */
private val LOG_AXIS = DoubleArray((HIGHEST_MIDI - LOWEST_MIDI) * BINS_PER_SEMITONE + 1) {
    LOWEST_MIDI + it.toDouble() / BINS_PER_SEMITONE
}

/** [spectrum], its bins [binHertz] apart, read at each pitch of [LOG_AXIS] by a straight line between bins. */
private fun logSpectrumOf(spectrum: DoubleArray, binHertz: Double) = DoubleArray(LOG_AXIS.size) {
    val bin = 440 * 2.0.pow((LOG_AXIS[it] - 69) / 12) / binHertz
    val below = bin.toInt()
    if (below >= spectrum.size - 1) spectrum.last()
    else spectrum[below] + (spectrum[below + 1] - spectrum[below]) * (bin - below)
}

/**
 * [logSpectrum] with each bin's running mean over an octave taken away and the rest divided by the running spread, so
 * a peak stands out against the broadband sound around it. What falls below the mean is 0.
 */
private fun whitened(logSpectrum: DoubleArray): DoubleArray {
    val means = runningMeanOf(logSpectrum)
    val deviations = runningMeanOf(DoubleArray(logSpectrum.size) { (logSpectrum[it] - means[it]).let { d -> d * d } })
    return DoubleArray(logSpectrum.size) {
        max(0.0, (logSpectrum[it] - means[it]) / sqrt(max(deviations[it], 1e-12)))
    }
}

/** The mean of [values] over [WHITENING_BINS] around each, counting values past either end as 0. */
private fun runningMeanOf(values: DoubleArray): DoubleArray {
    val before = WHITENING_BINS / 2
    return DoubleArray(values.size) { index ->
        var sum = 0.0
        for (other in index - before until index - before + WHITENING_BINS) if (other in values.indices) sum += values[other]
        sum / WHITENING_BINS
    }
}

/**
 * The log-frequency spectrum of each note of [NoteActivations.NOTES] alone: a narrow peak at each harmonic up to
 * [HARMONICS], each [HARMONIC_DECAY] as strong as the one below.
 */
private fun noteTemplates() = NoteActivations.NOTES.map { note ->
    DoubleArray(LOG_AXIS.size).also { template ->
        for (harmonic in 1..HARMONICS) {
            val pitch = note + 12 * log2(harmonic.toDouble())
            if (pitch > HIGHEST_MIDI) break
            val strength = HARMONIC_DECAY.pow(harmonic - 1)
            for (bin in LOG_AXIS.indices) {
                template[bin] += max(0.0, 1 - abs(LOG_AXIS[bin] - pitch) * BINS_PER_SEMITONE) * strength
            }
        }
    }
}

// long frames resolve a semitone at the low E, at about 20 frames a second
private val NOTE_FRAMING = Framing(frameSize = 8192, hopSize = 2048, fftSize = 16384)

// the pitch classes of a chroma, from C
internal const val PITCH_CLASSES = 12
private const val BINS_PER_SEMITONE = 3

// A1 through C8, the spectrum the notes are read from
private const val LOWEST_MIDI = 33
private const val HIGHEST_MIDI = 108
private const val WHITENING_BINS = 12 * BINS_PER_SEMITONE
private const val HARMONICS = 20
private const val HARMONIC_DECAY = 0.8
