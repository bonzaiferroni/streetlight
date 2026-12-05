package streetlight.model.music.analysis

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The pitch of the leading voice of a recording in each of its frames along [timeline], as a fractional midi number in
 * [midis], or NaN where no voice leads.
 */
class MelodyLine(val midis: DoubleArray, val timeline: FrameTimeline)

/**
 * The [MelodyLine] of [samples] at [sampleRate], after Salamon and Gómez's Melodia: each candidate pitch weighed by the
 * spectral peaks at its harmonics, the line the path through those weights that moves least, and the voice heard
 * where the path is at least [VOICING_SHARE] as strong as along most of its length. Where [bassAt] gives a bass note
 * at or below the floor of the voice's range, its harmonics are quieted first, so the bass's octave does not pass for
 * a sung note.
 */
fun melodyLineOf(samples: FloatArray, sampleRate: Int, bassAt: (Double) -> Int? = { null }): MelodyLine {
    val timeline = MELODY_FRAMING.timelineOf(sampleRate)
    val harmonicBins = (1..HARMONICS).map { harmonic ->
        IntArray(PITCH_BINS) { bin -> (harmonic * hertzOf(bin) * MELODY_FRAMING.fftSize / sampleRate).roundToInt() }
    }
    val saliences = magnitudeSpectraOf(samples, MELODY_FRAMING).mapIndexed { frame, spectrum ->
        bassAt(timeline.secondsOf(frame))?.takeIf { it <= LOWEST_MIDI }?.let { quietBass(spectrum, it, sampleRate) }
        FrameSalience.of(salienceOf(spectrum, harmonicBins))
    }.toList()
    val path = smoothestPathOf(saliences)
    val strengths = DoubleArray(path.size) { saliences[it].strengthAt(path[it]) }
    val typical = strengths.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
    val midis = DoubleArray(path.size) { frame ->
        if (strengths[frame] < VOICING_SHARE * typical) Double.NaN else LOWEST_MIDI + path[frame].toDouble() / BINS_PER_SEMITONE
    }
    return MelodyLine(midis, timeline)
}

/** [spectrum] with its bins at and beside each of the first [BASS_HARMONICS] harmonics of [bassMidi] scaled down. */
private fun quietBass(spectrum: DoubleArray, bassMidi: Int, sampleRate: Int) {
    val hertz = 440 * 2.0.pow((bassMidi - 69) / 12.0)
    for (harmonic in 1..BASS_HARMONICS) {
        val center = (harmonic * hertz * MELODY_FRAMING.fftSize / sampleRate).roundToInt()
        for (bin in center - 1..center + 1) if (bin in spectrum.indices) spectrum[bin] *= BASS_KEPT
    }
}

/**
 * A frame's salience kept small: the log of each pitch's salience scaled to the frame's [loudest], in [logs].
 */
private class FrameSalience(val logs: FloatArray, val loudest: Double) {
    /** The salience of the pitch at [bin], as it was before scaling. */
    fun strengthAt(bin: Int) = (exp(logs[bin].toDouble()) - LOG_FLOOR) * loudest

    companion object {
        fun of(salience: DoubleArray): FrameSalience {
            val loudest = salience.max().takeIf { it > 0 } ?: 1.0
            return FrameSalience(FloatArray(salience.size) { ln(salience[it] / loudest + LOG_FLOOR).toFloat() }, loudest)
        }
    }
}

/**
 * How strongly each candidate pitch sounds in [spectrum]: the sum over its harmonics, each [HARMONIC_DECAY] as strong
 * as the one below, of the spectral peak at or beside each harmonic's bin in [harmonicBins]. Only peaks within
 * [PEAK_FLOOR] of the frame's loudest count.
 */
private fun salienceOf(spectrum: DoubleArray, harmonicBins: List<IntArray>): DoubleArray {
    val floor = (spectrum.maxOrNull() ?: 0.0) * PEAK_FLOOR
    val peaks = DoubleArray(spectrum.size) { bin ->
        val at = spectrum[bin]
        val isPeak = at > floor && at >= spectrum.getOrElse(bin - 1) { 0.0 } && at >= spectrum.getOrElse(bin + 1) { 0.0 }
        if (isPeak) at else 0.0
    }
    // a harmonic may fall a bin either side of where it is reckoned
    val near = DoubleArray(peaks.size) { bin -> maxOf(peaks[bin], peaks.getOrElse(bin - 1) { 0.0 }, peaks.getOrElse(bin + 1) { 0.0 }) }
    val salience = DoubleArray(PITCH_BINS)
    harmonicBins.forEachIndexed { index, bins ->
        val weight = HARMONIC_DECAY.pow(index)
        for (bin in 0 until PITCH_BINS) if (bins[bin] < near.size) salience[bin] += weight * near[bins[bin]]
    }
    return salience
}

/**
 * The pitch bin in each frame of the path through [saliences] that gathers the most log salience, each frame's own
 * scaled to its loudest, less [JUMP_COST] for each bin the path moves between frames, however far.
 */
private fun smoothestPathOf(saliences: List<FrameSalience>): IntArray {
    if (saliences.isEmpty()) return IntArray(0)
    val logs = saliences.map { it.logs }
    var scores = DoubleArray(PITCH_BINS) { logs.first()[it].toDouble() }
    val previous = Array(logs.size) { ShortArray(PITCH_BINS) }
    for (frame in 1 until logs.size) {
        // the best way into each bin, from below and from above, found in two sweeps since the cost of a move is linear
        val best = scores.copyOf()
        val from = previous[frame]
        for (bin in 0 until PITCH_BINS) from[bin] = bin.toShort()
        for (bin in 1 until PITCH_BINS) {
            if (best[bin - 1] - JUMP_COST > best[bin]) {
                best[bin] = best[bin - 1] - JUMP_COST
                from[bin] = from[bin - 1]
            }
        }
        for (bin in PITCH_BINS - 2 downTo 0) {
            if (best[bin + 1] - JUMP_COST > best[bin]) {
                best[bin] = best[bin + 1] - JUMP_COST
                from[bin] = from[bin + 1]
            }
        }
        scores = DoubleArray(PITCH_BINS) { best[it] + logs[frame][it] }
    }
    val path = IntArray(logs.size)
    path[path.size - 1] = scores.indices.maxBy { scores[it] }
    for (frame in path.size - 1 downTo 1) path[frame - 1] = previous[frame][path[frame]].toInt()
    return path
}

/** The hertz of the candidate pitch at [bin]. */
private fun hertzOf(bin: Int) = 440 * 2.0.pow((LOWEST_MIDI + bin.toDouble() / BINS_PER_SEMITONE - 69) / 12)

// about 10 ms between frames, each long enough to part harmonics a semitone apart at the low end of a voice
private val MELODY_FRAMING = Framing(frameSize = 4096, hopSize = 480, fftSize = 8192)

// C3 through E6, a singing range that leaves out most of a guitar's bass
private const val LOWEST_MIDI = 48
private const val BINS_PER_SEMITONE = 5
private const val PITCH_BINS = 40 * BINS_PER_SEMITONE
private const val HARMONICS = 6
private const val HARMONIC_DECAY = 0.6

// 40 dB under the frame's loudest peak
private const val PEAK_FLOOR = 0.01
private const val LOG_FLOOR = 1e-3
private const val JUMP_COST = 0.05
private const val VOICING_SHARE = 0.7
private const val BASS_HARMONICS = 8
private const val BASS_KEPT = 0.5
