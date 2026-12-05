package streetlight.model.music.analysis

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * How strongly each of [notes] sounds in each of [frames], a recording's frames along [timeline], after Mauch and
 * Dixon's NNLS chroma: each frame's spectrum explained as a sum of notes whose harmonics fade one after another, so a
 * note's overtones count toward the note rather than toward the pitches they fall on.
 */
class NoteActivations(val frames: List<DoubleArray>, val timeline: FrameTimeline, val notes: IntRange) {
    /** Each frame's energy in each pitch class from C, summed over those of its notes in [within]. */
    fun chromaFrames(within: IntRange = notes): List<DoubleArray> = frames.map { frame ->
        DoubleArray(PITCH_CLASSES).also { chroma ->
            notes.forEachIndexed { index, note -> if (note in within) chroma[note % PITCH_CLASSES] += frame[index] }
        }
    }
}

/** The notes a [NoteActivations] weighs, by midi number, and the lowest pitch of the spectrum it reads them from. */
enum class NoteReach(val notes: IntRange, val spectrumFloor: Int) {
    /** E2 through E6, a guitar's range with a voice inside it, read from A1. */
    Guitar(40..88, 33),

    /** E1 through E6, down to a bass guitar's low string, read from C1. */
    Bass(28..88, 24),
}

/** The [NoteActivations] of [samples] at [sampleRate], over the notes of [reach]. */
fun noteActivationsOf(samples: FloatArray, sampleRate: Int, reach: NoteReach = NoteReach.Guitar): NoteActivations {
    val axis = logAxisOf(reach)
    val binHertz = sampleRate.toDouble() / NOTE_FRAMING.fftSize
    val solver = NonNegativeLeastSquares(noteTemplatesOf(reach, axis))
    val frames = magnitudeSpectraOf(samples, NOTE_FRAMING)
        .map { spectrum -> solver.solve(whitened(logSpectrumOf(spectrum, binHertz, axis))) }
        .toList()
    return NoteActivations(frames, NOTE_FRAMING.timelineOf(sampleRate), reach.notes)
}

/**
 * Whether [samples] at [sampleRate] sound below a guitar's low E, as a bass guitar does: their energy from
 * [BELOW_GUITAR_HERTZ] up to [GUITAR_FLOOR_HERTZ] at least [BELOW_GUITAR_SHARE] of that from the low E to an octave
 * and more above it. A guitar alone keeps under a hundredth of it.
 */
fun soundsBelowGuitar(samples: FloatArray, sampleRate: Int): Boolean {
    val binHertz = sampleRate.toDouble() / NOTE_FRAMING.fftSize
    var below = 0.0
    var above = 0.0
    for (spectrum in magnitudeSpectraOf(samples, NOTE_FRAMING)) {
        spectrum.forEachIndexed { bin, magnitude ->
            val hertz = bin * binHertz
            if (hertz >= BELOW_GUITAR_HERTZ && hertz < GUITAR_FLOOR_HERTZ) below += magnitude * magnitude
            else if (hertz >= GUITAR_E_HERTZ && hertz < GUITAR_BODY_HERTZ) above += magnitude * magnitude
        }
    }
    return above > 0 && below / above >= BELOW_GUITAR_SHARE
}

/** The midi pitch of each bin of the log-frequency spectrum [reach] reads, [BINS_PER_SEMITONE] to a semitone. */
private fun logAxisOf(reach: NoteReach) = DoubleArray((HIGHEST_MIDI - reach.spectrumFloor) * BINS_PER_SEMITONE + 1) {
    reach.spectrumFloor + it.toDouble() / BINS_PER_SEMITONE
}

/** [spectrum], its bins [binHertz] apart, read at each pitch of [axis] by a straight line between bins. */
private fun logSpectrumOf(spectrum: DoubleArray, binHertz: Double, axis: DoubleArray) = DoubleArray(axis.size) {
    val bin = 440 * 2.0.pow((axis[it] - 69) / 12) / binHertz
    val below = bin.toInt()
    if (below >= spectrum.size - 1) spectrum.last()
    else spectrum[below] + (spectrum[below + 1] - spectrum[below]) * (bin - below)
}

/**
 * [logSpectrum] with each bin's running mean over an octave taken away and the rest divided by the running spread, so
 * a peak stands out against the broadband sound around it. What falls below the mean is 0.
 */
private fun whitened(logSpectrum: DoubleArray): DoubleArray {
    val means = runningMeanOf(logSpectrum, WHITENING_BINS)
    val squares = DoubleArray(logSpectrum.size) { (logSpectrum[it] - means[it]).let { deviation -> deviation * deviation } }
    val deviations = runningMeanOf(squares, WHITENING_BINS)
    return DoubleArray(logSpectrum.size) {
        max(0.0, (logSpectrum[it] - means[it]) / sqrt(max(deviations[it], 1e-12)))
    }
}

/**
 * The spectrum on [axis] of each note of [reach] alone: a narrow peak at each harmonic up to [HARMONICS], each
 * [HARMONIC_DECAY] as strong as the one below.
 */
private fun noteTemplatesOf(reach: NoteReach, axis: DoubleArray) = reach.notes.map { note ->
    DoubleArray(axis.size).also { template ->
        for (harmonic in 1..HARMONICS) {
            val pitch = note + 12 * log2(harmonic.toDouble())
            if (pitch > HIGHEST_MIDI) break
            val strength = HARMONIC_DECAY.pow(harmonic - 1)
            for (bin in axis.indices) {
                template[bin] += max(0.0, 1 - abs(axis[bin] - pitch) * BINS_PER_SEMITONE) * strength
            }
        }
    }
}

// long frames resolve a semitone at the low E, at about 20 frames a second
private val NOTE_FRAMING = Framing(frameSize = 8192, hopSize = 2048, fftSize = 16384)

// the pitch classes of a chroma, from C
internal const val PITCH_CLASSES = 12
private const val BINS_PER_SEMITONE = 3

// C8, the top of the spectrum the notes are read from
private const val HIGHEST_MIDI = 108
private const val WHITENING_BINS = 12 * BINS_PER_SEMITONE
private const val HARMONICS = 20
private const val HARMONIC_DECAY = 0.8

// below a guitar's low E (82 Hz) to its floor, against the low E up past its second octave
private const val BELOW_GUITAR_HERTZ = 30.0
private const val GUITAR_FLOOR_HERTZ = 78.0
private const val GUITAR_E_HERTZ = 82.0
private const val GUITAR_BODY_HERTZ = 330.0
private const val BELOW_GUITAR_SHARE = 0.05
