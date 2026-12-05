package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import streetlight.model.music.TimeSignature
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The beats of a recording at [beatSeconds], in [time], the beat at [downbeatPhase] and every bar of beats after it
 * falling on a downbeat.
 */
@Serializable
data class BeatGrid(
    val beatSeconds: List<Double>,
    val time: TimeSignature,
    val downbeatPhase: Int,
) {
    /** Whether the beat at [index] falls on a downbeat. */
    fun isDownbeat(index: Int) = (index - downbeatPhase).mod(time.beats) == 0
}

/**
 * The [BeatGrid] of a recording at the tempo and time of [tempo]: its beats tracked through [curve], and its
 * downbeats where the chords of [notes] change most.
 */
fun beatGridOf(curve: OnsetCurve, notes: NoteActivations, tempo: TempoGuess): BeatGrid {
    val beatSeconds = beatSecondsOf(curve, tempo.bpm)
    return BeatGrid(beatSeconds, tempo.time, downbeatPhaseOf(beatSeconds, notes, tempo.time.beats))
}

/**
 * The seconds of each beat of [curve] at [bpm], after Ellis: of all paths through its onsets, the one that gathers the
 * most onset strength while each step between beats stays near the period of [bpm].
 */
private fun beatSecondsOf(curve: OnsetCurve, bpm: Double): List<Double> {
    val envelope = envelopeOf(curve)
    val size = envelope.size
    if (size == 0) return emptyList()
    val period = 60.0 / bpm / curve.timeline.hopSeconds
    val lags = (period / 2).roundToInt()..(2 * period).roundToInt()
    val penalties = lags.map { lag -> ln(lag / period).let { -TIGHTNESS * it * it } }
    val scores = envelope.copyOf()
    val previous = IntArray(size) { -1 }
    for (frame in lags.first until size) {
        var best = Double.NEGATIVE_INFINITY
        var bestFrame = -1
        lags.forEachIndexed { index, lag ->
            val before = frame - lag
            if (before >= 0 && scores[before] + penalties[index] > best) {
                best = scores[before] + penalties[index]
                bestFrame = before
            }
        }
        if (best > 0) {
            scores[frame] = envelope[frame] + best
            previous[frame] = bestFrame
        }
    }
    // the path ends at the best score within the last period
    var frame = (max(0, size - period.toInt()) until size).maxBy { scores[it] }
    val frames = mutableListOf(frame)
    while (previous[frame] >= 0) {
        frame = previous[frame]
        frames.add(frame)
    }
    return frames.asReversed().map { curve.timeline.secondsOf(it) }
}

/** The onsets of [curve] that stand above the half second around them, in units of their spread. */
private fun envelopeOf(curve: OnsetCurve): DoubleArray {
    val strengths = curve.strengths
    val width = max(1, (ENVELOPE_SECONDS / curve.timeline.hopSeconds).toInt())
    val means = runningMeanOf(strengths, width)
    val raised = DoubleArray(strengths.size) { max(0.0, strengths[it] - means[it]) }
    val mean = raised.average()
    val spread = sqrt(raised.sumOf { (it - mean) * (it - mean) } / raised.size)
    return if (spread > 0) DoubleArray(raised.size) { raised[it] / spread } else raised
}

/**
 * The beat of the first [beatsPerBar] of [beatSeconds] whose every bar's beat later sees the chords of [notes] change
 * most. Each beat's chroma is read from half a beat before it, so a chord pushed ahead of the bar line counts on the
 * beat it leads into.
 */
private fun downbeatPhaseOf(beatSeconds: List<Double>, notes: NoteActivations, beatsPerBar: Int): Int {
    val chromas = notes.chromaFrames()
    if (beatSeconds.size < beatsPerBar || chromas.isEmpty()) return 0
    val period = beatSeconds.zipWithNext { a, b -> b - a }.sorted().let { it[it.size / 2] }
    val starts = beatSeconds.map { max(0.0, it - period / 2) } + (beatSeconds.last() + period / 2)
    val frames = starts.map { notes.timeline.frameAt(it).coerceIn(0, chromas.size - 1) }
    val beatChromas = frames.zipWithNext { from, to ->
        val span = chromas.subList(from, max(from + 1, to))
        unitOf(DoubleArray(PITCH_CLASSES) { pitchClass -> span.sumOf { it[pitchClass] } })
    }
    val changes = listOf(0.0) + beatChromas.zipWithNext { before, after -> 1 - dotOf(before, after) }
    return (0 until beatsPerBar).maxBy { phase ->
        changes.indices.filter { it % beatsPerBar == phase }.map { changes[it] }.average()
    }
}

// how far a step between beats may stray from the period: the higher, the steadier the beat
private const val TIGHTNESS = 300.0
private const val ENVELOPE_SECONDS = 0.5
