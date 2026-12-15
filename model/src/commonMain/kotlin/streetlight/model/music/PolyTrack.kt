package streetlight.model.music

import kampfire.model.Labeled
import kotlinx.serialization.Serializable

/** A polyphonic track played on [instrument], any number of notes sounding together, each on its own. */
@Serializable
data class PolyTrack(
    override val trackId: TrackId,
    override val musicId: MusicId,
    override val name: String,
    override val notations: List<Passage>,
    override val arrangements: List<Arrangement>,
    override val sections: Map<SectionId, NotationId>,
    override val capo: Int? = null,
    val instrument: PolyInstrument = PolyInstrument.Piano,
) : Track {
    override val trackType get() = TrackType.Poly
}

/** The instrument that sounds a poly track. */
@Serializable
enum class PolyInstrument : Labeled {
    Piano, Keyboard, Guitar;

    override val label get() = name
}

/**
 * The [notes] of a poly notation, sorted by start and then by pitch, with no two of one pitch sounding at once. Those
 * before its [downbeat] are a pickup that sounds at the end of the measure before it.
 */
@Serializable
data class Passage(
    override val notationId: NotationId,
    override val name: String?,
    val notes: List<PolyNote>,
    override val length: Beats,
    override val downbeat: Beats = Beats(0),
    override val measuresPerLine: Int = 4,
    override val dynamic: Dynamic = Dynamic.MezzoForte,
) : Notation {
    override val trackType get() = TrackType.Poly
    override val articulation get() = Articulation.Normal
}

/** A note at [interval] held for [beats], [start] after its passage's first downbeat, or before it when negative. */
@Serializable
data class PolyNote(
    val start: Beats,
    val interval: Interval,
    val beats: Beats,
)

/** The position in [Passage.notes] of the note at [interval] that starts at [start], `null` for none. */
fun Passage.positionOf(start: Beats, interval: Interval) =
    notes.indexOfFirst { it.start == start && it.interval == interval }.takeIf { it >= 0 }

/**
 * The time around [start] no note at [interval] sounds in, from the note of that pitch before it to the one after, or to
 * the end and to the earliest a pickup may start in measures of [measure]. `null` when its pitch sounds at [start], or
 * when [start] is outside those edges.
 */
fun Passage.gapOf(start: Beats, interval: Interval, measure: Beats): ClosedRange<Beats>? {
    val earliest = earliestStartOf(measure)
    if (start < earliest || start >= length || soundsIn(start, start + Beats(1), interval)) return null
    val before = notes.lastOrNull { it.interval == interval && it.start < start }
    return maxOf(before?.end ?: earliest, earliest)..endLimitOf(start, interval)
}

/**
 * This passage with a note at [interval] [beats] long placed at [start], cut short where its [gapOf] ends, and unchanged
 * where it has none in measures of [measure].
 */
fun Passage.addNote(start: Beats, beats: Beats, interval: Interval, measure: Beats): Passage {
    val gap = gapOf(start, interval, measure) ?: return this
    if (beats.ticks <= 0) return this
    return withNotes(notes + PolyNote(start, interval, minOf(beats, gap.endInclusive - start)))
}

/** This passage without the note at [notePosition]. */
fun Passage.removeNote(notePosition: Int) =
    if (notePosition in notes.indices) withNotes(notes.filterIndexed { index, _ -> index != notePosition }) else this

/**
 * The ticks the note at [notePosition] may move, earlier ones negative: as far as the notes of its pitch beside it, the
 * end, and a pickup in measures of [measure] allow.
 */
fun Passage.shiftRangeOf(notePosition: Int, measure: Beats): IntRange {
    val note = notes.getOrNull(notePosition) ?: return 0..0
    val before = notes.take(notePosition).lastOrNull { it.interval == note.interval }
    val earliest = maxOf(before?.end ?: earliestStartOf(measure), earliestStartOf(measure))
    val latest = endLimitOf(note.start, note.interval) - note.beats
    // a note already past a limit may stay where it is
    return minOf((earliest - note.start).ticks, 0)..maxOf((latest - note.start).ticks, 0)
}

/** This passage with the note at [notePosition] moved [ticks] later, or earlier when negative, within its [shiftRangeOf]. */
fun Passage.shiftNote(notePosition: Int, ticks: Int, measure: Beats): Passage {
    val note = notes.getOrNull(notePosition) ?: return this
    val shift = ticks.coerceIn(shiftRangeOf(notePosition, measure))
    return withNoteAt(notePosition, note.copy(start = note.start + Beats(shift)))
}

/** This passage with the note at [notePosition] [beats] long, cut short at the next note of its pitch or the end. */
fun Passage.resizeNote(notePosition: Int, beats: Beats): Passage {
    val note = notes.getOrNull(notePosition) ?: return this
    if (beats.ticks <= 0) return this
    return withNoteAt(notePosition, note.copy(beats = minOf(beats, endLimitOf(note.start, note.interval) - note.start)))
}

/** This passage with the note at [notePosition] at [interval], unchanged when that pitch already sounds during it. */
fun Passage.repitchNote(notePosition: Int, interval: Interval): Passage {
    val note = notes.getOrNull(notePosition) ?: return this
    if (note.interval == interval || soundsIn(note.start, note.end, interval)) return this
    return withNoteAt(notePosition, note.copy(interval = interval))
}

/** This passage a [measure] longer, after filling a last measure that falls short, so every measure it adds is whole. */
fun Passage.addMeasure(measure: Beats): Passage {
    val short = length.ticks.mod(measure.ticks)
    return copy(length = length + measure + if (short > 0) Beats(measure.ticks - short) else Beats(0))
}

/** This passage without its last measure of [measure], whole or short, unchanged unless no note sounds in it. */
fun Passage.removeMeasure(measure: Beats): Passage {
    if (!isLastMeasureEmpty(measure)) return this
    return copy(length = lastMeasureOf(measure) ?: return this)
}

/** Whether this passage has a measure of [measure] past its downbeat, and no note sounds in its last one. */
fun Passage.isLastMeasureEmpty(measure: Beats): Boolean {
    val start = lastMeasureOf(measure) ?: return false
    return notes.none { it.end > start }
}

/** Where the last measure of [measure] starts from this passage's downbeat, `null` when it has none. */
private fun Passage.lastMeasureOf(measure: Beats) = lastMeasureStartOf(measure)?.let { Beats(it) - downbeat }

/** Where this note ends, counted as its start is. */
internal val PolyNote.end get() = start + beats

/** Whether a note at [interval] sounds at any time from [start] until [end]. */
private fun Passage.soundsIn(start: Beats, end: Beats, interval: Interval) =
    notes.any { it.interval == interval && it.start < end && it.end > start }

/** The latest a note at [interval] starting at [start] may end: where the next of its pitch starts, or the passage ends. */
private fun Passage.endLimitOf(start: Beats, interval: Interval) =
    notes.firstOrNull { it.interval == interval && it.start > start }?.start ?: length

/** The earliest a note may start, as a pickup is shorter than a [measure]. */
private fun earliestStartOf(measure: Beats) = SHORTEST_REST - measure

private fun Passage.withNoteAt(notePosition: Int, note: PolyNote) =
    withNotes(notes.mapIndexed { index, it -> if (index == notePosition) note else it })

/** This passage holding [notes], put in order, with a pickup that reaches back to the first of them. */
private fun Passage.withNotes(notes: List<PolyNote>): Passage {
    val sorted = notes.sortedWith(compareBy({ it.start }, { it.interval.semitones }))
    return copy(notes = sorted, downbeat = Beats(maxOf(0, -(sorted.firstOrNull()?.start?.ticks ?: 0))))
}

/** What an edit leaves of the measure before the downbeat at the least, a sixteenth. */
private val SHORTEST_REST = Beats.of(1, 4)
