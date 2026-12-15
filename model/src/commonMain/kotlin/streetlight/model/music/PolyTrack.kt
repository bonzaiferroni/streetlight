package streetlight.model.music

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
enum class PolyInstrument { Piano, Guitar }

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
) : Notation {
    override val trackType get() = TrackType.Poly
    override val articulation get() = Articulation.Normal
    override val dynamic get() = Dynamic.MezzoForte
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
 * This passage with a note at [interval] [beats] long placed at [start], cut short at the next note of its pitch or the
 * end. Unchanged when its pitch sounds there already, or when [start] is past the end or too early for a pickup in
 * measures of [measure].
 */
fun Passage.addNote(start: Beats, beats: Beats, interval: Interval, measure: Beats): Passage {
    if (start >= length || start < earliestStartOf(measure) || soundsIn(start, start + Beats(1), interval)) return this
    val end = minOf(start + beats, endLimitOf(start, interval))
    if (end <= start) return this
    return withNotes(notes + PolyNote(start, interval, end - start))
}

/** This passage without the note at [notePosition]. */
fun Passage.removeNote(notePosition: Int) =
    if (notePosition in notes.indices) withNotes(notes.filterIndexed { index, _ -> index != notePosition }) else this

/**
 * This passage with the note at [notePosition] moved [ticks] later, or earlier when negative, as far as the notes of its
 * pitch beside it, the end, and a pickup in measures of [measure] allow.
 */
fun Passage.shiftNote(notePosition: Int, ticks: Int, measure: Beats): Passage {
    val note = notes.getOrNull(notePosition) ?: return this
    val before = notes.take(notePosition).lastOrNull { it.interval == note.interval }
    val earliest = maxOf(before?.end ?: earliestStartOf(measure), earliestStartOf(measure))
    val latest = endLimitOf(note.start, note.interval) - note.beats
    // a note already past a limit may stay where it is
    val start = Beats(note.start.ticks + ticks).coerceIn(minOf(earliest, note.start), maxOf(latest, note.start))
    return withNoteAt(notePosition, note.copy(start = start))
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

private val PolyNote.end get() = start + beats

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
