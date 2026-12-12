package streetlight.model.music.analysis

import streetlight.model.music.Beats
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MelodyNote
import streetlight.model.music.Phrase
import kotlin.math.abs
import kotlin.math.roundToInt

/** A note listened for against a click: its [midi] pitch, from [tick] ticks after the click's first downbeat, [beats] long. */
data class ListenedNote(val tick: Int, val beats: Beats, val midi: Int)

/**
 * The notes of [line] against a click whose first downbeat falls [downbeatSeconds] into it, at [secondsPerTick]: a note
 * lasts while the pitch stays within [NOTE_SPREAD] semitones of its median so far and no onset of [onsetSeconds] cuts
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
    for (span in listenedSpansOf(line, onsetSeconds)) {
        val start = maxOf(end, snappedTickOf(span.startSeconds))
        val stop = snappedTickOf(span.endSeconds)
        if (stop <= start) continue
        notes.add(ListenedNote(start, Beats(stop - start), snapMidi(span.midi)))
        end = stop
    }
    return notes
}

/** A span of one pitch, [midi] at the median of its frames, sung from [startSeconds] to [endSeconds]. */
private class ListenedSpan(val startSeconds: Double, val endSeconds: Double, val midi: Double)

/** The spans of one pitch in [line], each cut where it strays from its median or at an onset of [onsetSeconds]. */
private fun listenedSpansOf(line: MelodyLine, onsetSeconds: List<Double>): List<ListenedSpan> {
    val onsetFrames = onsetSeconds.map { line.timeline.frameAt(it) }.toSet()
    val spans = mutableListOf<ListenedSpan>()
    val frames = mutableListOf<Double>()
    var first = 0
    fun close(next: Int) {
        if (frames.isEmpty()) return
        val start = line.timeline.secondsOf(first)
        val end = line.timeline.secondsOf(next)
        if (end - start >= MIN_NOTE_SECONDS) spans.add(ListenedSpan(start, end, medianOf(frames)))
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
    return spans
}

/**
 * This phrase with [notes] in measures of [measure], each where it was played in its measure and pitched in [key], the
 * empty measures before the first left out: after the last measure that holds a note, or on an empty phrase from its
 * first measure, or as its pickup when the first note falls in the second half of its measure. Notes past [maxLength]
 * are cut off, and the last measure is filled out with rest.
 */
fun Phrase.withListenedNotes(notes: List<ListenedNote>, measure: Beats, key: Key, maxLength: Beats?): Phrase {
    val placement = listenedPlacementOf(notes.firstOrNull()?.tick ?: return this, measure)
    val limit = maxLength?.let { placement.downbeat.ticks + it.ticks } ?: Int.MAX_VALUE
    val placed = keptNotesOf(placement.start).toMutableList()
    var cursor = placement.start
    for (note in notes) {
        val tick = maxOf(note.tick + placement.shift, cursor)
        val end = minOf(note.tick + placement.shift + note.beats.ticks, limit)
        if (end <= tick) continue
        if (tick > cursor) placed.add(MelodyNote(null, Beats(tick - cursor)))
        placed.add(MelodyNote(Interval.ofMidi(note.midi, key), Beats(end - tick)))
        cursor = end
    }
    // out to the end of the last measure, from the downbeat
    val pastDownbeat = (cursor - placement.downbeat.ticks).coerceAtLeast(0)
    val measureEnd = placement.downbeat.ticks + (pastDownbeat + measure.ticks - 1) / measure.ticks * measure.ticks
    val end = minOf(measureEnd, limit)
    if (end > cursor) placed.add(MelodyNote(null, Beats(end - cursor)))
    return copy(notes = placed, downbeat = placement.downbeat)
}

/**
 * The beats of the click after a first note at [firstTick] that this phrase can still take in measures of [measure],
 * no more than [maxLength] past its downbeat, `null` when nothing limits it.
 */
fun Phrase.listenBeatsOf(firstTick: Int, measure: Beats, maxLength: Beats?): Beats? {
    maxLength ?: return null
    val placement = listenedPlacementOf(firstTick, measure)
    return Beats((placement.downbeat.ticks + maxLength.ticks - (firstTick + placement.shift)).coerceAtLeast(0))
}

/**
 * Where listened notes go in a phrase: each [shift] ticks from its tick on the click, the phrase's [downbeat] after
 * them, and its notes kept up to [start], where the listened measures begin.
 */
private class ListenedPlacement(val shift: Int, val downbeat: Beats, val start: Int)

/** The [ListenedPlacement] of listened notes whose first falls at [firstTick] on the click, in measures of [measure]. */
private fun Phrase.listenedPlacementOf(firstTick: Int, measure: Beats): ListenedPlacement {
    val firstMeasure = firstTick.floorDiv(measure.ticks) * measure.ticks
    val offset = firstTick - firstMeasure
    if (notes.any { it.interval != null }) {
        val start = downbeat.ticks + usedTicksOf(measure)
        return ListenedPlacement(start - firstMeasure, downbeat, start)
    }
    if (offset * 2 >= measure.ticks) return ListenedPlacement(-firstTick, Beats(measure.ticks - offset), 0)
    return ListenedPlacement(-firstMeasure, Beats(0), 0)
}

/** The ticks past the downbeat of the measures up to the last that holds a note, none before the downbeat. */
private fun Phrase.usedTicksOf(measure: Beats): Int {
    var tick = 0
    var lastEnd = 0
    for (note in notes) {
        tick += note.beats.ticks
        if (note.interval != null) lastEnd = tick
    }
    val past = (lastEnd - downbeat.ticks).coerceAtLeast(0)
    return (past + measure.ticks - 1) / measure.ticks * measure.ticks
}

/** The notes of an existing phrase kept up to [start] ticks, cut where one crosses it, and rest out to it. */
private fun Phrase.keptNotesOf(start: Int): List<MelodyNote> {
    if (notes.none { it.interval != null }) return emptyList()
    val kept = mutableListOf<MelodyNote>()
    var tick = 0
    for (note in notes) {
        if (tick >= start) break
        val beats = minOf(note.beats.ticks, start - tick)
        kept.add(note.copy(beats = Beats(beats)))
        tick += beats
    }
    if (tick < start) kept.add(MelodyNote(null, Beats(start - tick)))
    return kept
}

/** The median of [values], the upper of the middle two when even. */
private fun medianOf(values: List<Double>) = values.sorted()[values.size / 2]

// how far, in semitones, a pitch may stray from its note before it starts the next
private const val NOTE_SPREAD = 0.6
private const val MIN_NOTE_SECONDS = 0.1
