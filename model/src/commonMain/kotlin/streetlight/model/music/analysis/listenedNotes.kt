package streetlight.model.music.analysis

import streetlight.model.music.Beats
import kotlin.math.abs
import kotlin.math.roundToInt

/** A note listened for against a click: its [midi] pitch, from [tick] ticks after the click's first downbeat, [beats] long. */
data class ListenedNote(val tick: Int, val beats: Beats, val midi: Int)

/**
 * The notes of [line] against a click whose first downbeat falls [downbeatSeconds] into it, at [secondsPerTick]: a note
 * runs while the pitch stays within [NOTE_SPREAD] semitones of its median so far and no onset of [onsetSeconds] cuts
 * it, notes under [MIN_NOTE_SECONDS] are let go, and each is pitched at [snapMidi] of its median and placed on the
 * nearest tick of a grid [snapTicks] apart. A note that would start where the one before still holds begins where it
 * ends; one left without length is let go.
 */
fun listenedNotesOf(
    line: MelodyLine,
    onsetSeconds: List<Double>,
    downbeatSeconds: Double,
    secondsPerTick: Double,
    snapTicks: Int,
    snapMidi: (Double) -> Int = { it.roundToInt() },
): List<ListenedNote> {
    fun snappedTickOf(seconds: Double) =
        ((seconds - downbeatSeconds) / secondsPerTick / snapTicks).roundToInt() * snapTicks
    val notes = mutableListOf<ListenedNote>()
    var end = Int.MIN_VALUE
    for (run in listenedRunsOf(line, onsetSeconds)) {
        val start = maxOf(end, snappedTickOf(run.startSeconds))
        val stop = snappedTickOf(run.endSeconds)
        if (stop <= start) continue
        notes.add(ListenedNote(start, Beats(stop - start), snapMidi(run.midi)))
        end = stop
    }
    return notes
}

/** A run of one pitch, [midi] at the median of its frames, sung from [startSeconds] to [endSeconds]. */
private class ListenedRun(val startSeconds: Double, val endSeconds: Double, val midi: Double)

/** The runs of one pitch in [line], each cut where it strays from its median or at an onset of [onsetSeconds]. */
private fun listenedRunsOf(line: MelodyLine, onsetSeconds: List<Double>): List<ListenedRun> {
    val onsetFrames = onsetSeconds.map { line.timeline.frameAt(it) }.toSet()
    val runs = mutableListOf<ListenedRun>()
    val frames = mutableListOf<Double>()
    var first = 0
    fun close(next: Int) {
        if (frames.isEmpty()) return
        val start = line.timeline.secondsOf(first)
        val end = line.timeline.secondsOf(next)
        if (end - start >= MIN_NOTE_SECONDS) runs.add(ListenedRun(start, end, medianOf(frames)))
        frames.clear()
    }
    line.midis.forEachIndexed { frame, midi ->
        if (midi.isNaN()) return@forEachIndexed close(frame)
        if (frame in onsetFrames) close(frame)
        if (frames.isNotEmpty() && abs(midi - medianOf(frames)) > NOTE_SPREAD) close(frame)
        if (frames.isEmpty()) first = frame
        frames.add(midi)
    }
    close(line.midis.size)
    return runs
}

/** The median of [values], the upper of the middle two when even. */
private fun medianOf(values: List<Double>) = values.sorted()[values.size / 2]

// how far, in semitones, a pitch may stray from its note before it starts the next
private const val NOTE_SPREAD = 0.6
private const val MIN_NOTE_SECONDS = 0.1
