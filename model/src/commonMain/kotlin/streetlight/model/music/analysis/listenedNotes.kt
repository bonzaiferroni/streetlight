package streetlight.model.music.analysis

import streetlight.model.music.Beats
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MelodyNote
import streetlight.model.music.Phrase
import kotlin.math.abs
import kotlin.math.roundToInt

/** A note listened for: its [midi] pitch, from [tick] ticks after listening starts, [beats] long. */
data class ListenedNote(val tick: Int, val beats: Beats, val midi: Int)

/**
 * The notes of [line] listened for from [startSeconds] into it, at [secondsPerTick]: a note
 * lasts while the pitch stays within [NOTE_SPREAD] semitones of its median so far, through gaps without pitch up to
 * [MAX_GAP_SECONDS], until an onset of [onsetSeconds] comes with a new pitch; notes under [MIN_NOTE_SECONDS] are let
 * go.
 * Each starts at its attack, holds on to the next across a short silence as a sung line runs together, is pitched at
 * [snapMidi] of its median and is placed on the nearest tick of a grid [snapTicks] apart. A note that would start where
 * the one before still holds begins where it ends; one left without length is let go.
 */
fun listenedNotesOf(
    line: MelodyLine,
    onsetSeconds: List<Double>,
    startSeconds: Double,
    secondsPerTick: Double,
    snapTicks: Int,
    snapMidi: (Double) -> Int = { it.roundToInt() },
): List<ListenedNote> {
    fun snappedTickOf(seconds: Double) =
        ((seconds - startSeconds) / secondsPerTick / snapTicks).roundToInt() * snapTicks
    val notes = mutableListOf<ListenedNote>()
    var end = Int.MIN_VALUE
    for (span in heldSpansOf(attackedSpansOf(listenedSpansOf(line, onsetSeconds), onsetSeconds))) {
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

/**
 * [spans] each started at the last onset of [onsetSeconds] up to [ATTACK_REACH_SECONDS] before it, or else
 * [PITCH_LAG_SECONDS] earlier, as a sung pitch settles a moment after its attack; never before the span ahead starts.
 */
private fun attackedSpansOf(spans: List<ListenedSpan>, onsetSeconds: List<Double>): List<ListenedSpan> {
    var floor = Double.NEGATIVE_INFINITY
    return spans.map { span ->
        val reach = span.startSeconds - ATTACK_REACH_SECONDS..span.startSeconds + ONSET_SLACK_SECONDS
        val attack = onsetSeconds.firstOrNull { it in reach }
        val start = maxOf(attack ?: (span.startSeconds - PITCH_LAG_SECONDS), floor)
        floor = start + START_SPACING_SECONDS
        ListenedSpan(start, span.endSeconds, span.midi)
    }
}

/** [spans] each held on to the next when the silence between them is no more than [LEGATO_GAP_SECONDS]. */
private fun heldSpansOf(spans: List<ListenedSpan>) = spans.mapIndexed { index, span ->
    val next = spans.getOrNull(index + 1)
    if (next == null || next.startSeconds - span.endSeconds > LEGATO_GAP_SECONDS) span
    else ListenedSpan(span.startSeconds, next.startSeconds, span.midi)
}

/**
 * The spans of one pitch in [line], each cut where it strays from its median, at a gap without pitch longer than
 * [MAX_GAP_SECONDS], or at an onset of [onsetSeconds] that changes the pitch.
 */
private fun listenedSpansOf(line: MelodyLine, onsetSeconds: List<Double>): List<ListenedSpan> {
    val onsetFrames = onsetSeconds.map { line.timeline.frameAt(it) }.toSet()
    val spans = mutableListOf<ListenedSpan>()
    val frames = mutableListOf<Double>()
    var first = 0
    var gapStart: Int? = null
    fun close(next: Int) {
        if (frames.isEmpty()) return
        val start = line.timeline.secondsOf(first)
        val end = line.timeline.secondsOf(next)
        if (end - start >= MIN_NOTE_SECONDS) spans.add(ListenedSpan(start, end, medianOf(frames)))
        frames.clear()
    }
    line.midis.forEachIndexed { frame, midi ->
        if (midi.isNaN()) {
            // a consonant or a breath leaves the pitch for a moment without ending the note
            val gap = gapStart ?: frame.also { gapStart = it }
            if (line.timeline.secondsOf(frame) - line.timeline.secondsOf(gap) > MAX_GAP_SECONDS) close(gap)
            return@forEachIndexed
        }
        gapStart = null
        val drift = if (frames.isEmpty()) 0.0 else abs(midi - medianOf(frames))
        if (frame in onsetFrames && drift > ONSET_CHANGE) close(frame)
        else if (drift > NOTE_SPREAD) close(frame)
        if (frames.isEmpty()) first = frame
        frames.add(midi)
    }
    close(gapStart ?: line.midis.size)
    return spans
}

/**
 * The tick, from this phrase's downbeat, where listening for its notes starts in measures of [measure]: the measure
 * before the downbeat on an empty phrase, so it may take a pickup, and otherwise the end of the last measure that holds
 * a note.
 */
fun Phrase.listenStartOf(measure: Beats) = if (isEmptyOfNotes()) -measure.ticks else usedTicksOf(measure)

/**
 * This phrase with [notes], listened for from [listenStartOf] in measures of [measure], pitched in [key]. On an empty
 * phrase, those before the downbeat make its pickup, which starts at the first of them. Notes past [maxLength] are cut
 * off, and the last measure is filled out with rest.
 */
fun Phrase.withListenedNotes(notes: List<ListenedNote>, measure: Beats, key: Key, maxLength: Beats?): Phrase {
    val first = notes.firstOrNull() ?: return this
    // where the notes' ticks count from in the phrase, and its downbeat after them
    val isEmpty = isEmptyOfNotes()
    val pickupStart = minOf(first.tick, measure.ticks)
    val origin = if (isEmpty) -pickupStart else downbeat.ticks + usedTicksOf(measure)
    val placedDownbeat = if (isEmpty) Beats(measure.ticks - pickupStart) else downbeat
    val limit = maxLength?.let { placedDownbeat.ticks + it.ticks } ?: Int.MAX_VALUE
    val start = maxOf(origin, 0)
    val placed = keptNotesOf(start).toMutableList()
    var cursor = start
    for (note in notes) {
        val tick = maxOf(origin + note.tick, cursor)
        val end = minOf(origin + note.tick + note.beats.ticks, limit)
        if (end <= tick) continue
        if (tick > cursor) placed.add(MelodyNote(null, Beats(tick - cursor)))
        placed.add(MelodyNote(Interval.ofMidi(note.midi, key), Beats(end - tick)))
        cursor = end
    }
    // out to the end of the last measure, from the downbeat
    val pastDownbeat = (cursor - placedDownbeat.ticks).coerceAtLeast(0)
    val measureEnd = placedDownbeat.ticks + (pastDownbeat + measure.ticks - 1) / measure.ticks * measure.ticks
    val end = minOf(measureEnd, limit)
    if (end > cursor) placed.add(MelodyNote(null, Beats(end - cursor)))
    return copy(notes = placed, downbeat = placedDownbeat)
}

/**
 * The beats from [listenStartOf] in measures of [measure] that this phrase can still take, no more than [maxLength]
 * past its downbeat, `null` when nothing limits it.
 */
fun Phrase.listenBeatsOf(measure: Beats, maxLength: Beats?): Beats? =
    maxLength?.let { Beats((it.ticks - listenStartOf(measure)).coerceAtLeast(0)) }

/** Whether this phrase holds no note, only rests or nothing. */
private fun Phrase.isEmptyOfNotes() = notes.none { it.interval != null }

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
    if (isEmptyOfNotes()) return emptyList()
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
private const val NOTE_SPREAD = 1.0
private const val ONSET_CHANGE = 0.5
private const val MAX_GAP_SECONDS = 0.12
private const val ATTACK_REACH_SECONDS = 0.15
private const val PITCH_LAG_SECONDS = 0.08
private const val LEGATO_GAP_SECONDS = 0.4
// an onset this near past a span's start still counts as its attack
private const val ONSET_SLACK_SECONDS = 0.02
private const val START_SPACING_SECONDS = 0.05
private const val MIN_NOTE_SECONDS = 0.1
