package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A note of the leading voice heard on a [BeatGrid]: its [midi] pitch, from half beat [startHalfBeat], counted from the
 * grid's first beat, held for [halfBeats].
 */
@Serializable
data class HeardNote(val startHalfBeat: Int, val halfBeats: Int, val midi: Int)

/**
 * The notes of [line] on [grid]: a note runs while the pitch stays within [NOTE_SPREAD] semitones of its median so
 * far, notes under [MIN_NOTE_SECONDS] are let go, and each is placed on the nearest half beat. A note that would start
 * where the one before still holds begins where it ends; one left without length is let go.
 */
fun heardNotesOf(line: MelodyLine, grid: BeatGrid): List<HeardNote> {
    if (grid.beatSeconds.size < 2) return emptyList()
    val notes = mutableListOf<HeardNote>()
    var end = Int.MIN_VALUE
    for (run in pitchRunsOf(line)) {
        val start = maxOf(end, (beatPositionOf(run.startSeconds, grid) * 2).roundToInt())
        val stop = (beatPositionOf(run.endSeconds, grid) * 2).roundToInt()
        if (stop <= start) continue
        notes.add(HeardNote(start, stop - start, run.midi))
        end = stop
    }
    return notes
}

/** A run of one pitch, [midi], sung from [startSeconds] to [endSeconds]. */
private class PitchRun(val startSeconds: Double, val endSeconds: Double, val midi: Int)

/** The runs of one pitch in [line], each pitched at the median of its frames. */
private fun pitchRunsOf(line: MelodyLine): List<PitchRun> {
    val runs = mutableListOf<PitchRun>()
    val frames = mutableListOf<Double>()
    var first = 0
    fun close(next: Int) {
        if (frames.isEmpty()) return
        val start = line.timeline.secondsOf(first)
        val end = line.timeline.secondsOf(next)
        if (end - start >= MIN_NOTE_SECONDS) runs.add(PitchRun(start, end, medianOf(frames).roundToInt()))
        frames.clear()
    }
    line.midis.forEachIndexed { frame, midi ->
        if (midi.isNaN()) return@forEachIndexed close(frame)
        if (frames.isNotEmpty() && abs(midi - medianOf(frames)) > NOTE_SPREAD) close(frame)
        if (frames.isEmpty()) first = frame
        frames.add(midi)
    }
    close(line.midis.size)
    return runs
}

/** The beat of [grid] at [seconds], counting between beats in proportion, and before or after them at its median pace. */
internal fun beatPositionOf(seconds: Double, grid: BeatGrid): Double {
    val beats = grid.beatSeconds
    val period = beatPeriodOf(beats)
    if (seconds <= beats.first()) return (seconds - beats.first()) / period
    if (seconds >= beats.last()) return beats.size - 1 + (seconds - beats.last()) / period
    val after = beats.indexOfFirst { it > seconds }
    return after - 1 + (seconds - beats[after - 1]) / (beats[after] - beats[after - 1])
}

/** The median of [values], the upper of the middle two when even. */
private fun medianOf(values: List<Double>) = values.sorted()[values.size / 2]

// how far, in semitones, a pitch may stray from its note before it starts the next
private const val NOTE_SPREAD = 0.6
private const val MIN_NOTE_SECONDS = 0.1
