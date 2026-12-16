package streetlight.model.music

import kotlinx.serialization.Serializable

@Serializable
data class ChordTrack(
    override val trackId: TrackId,
    override val musicId: MusicId,
    override val name: String,
    override val notations: List<Progression>,
    override val arrangements: List<Arrangement>,
    override val sections: Map<SectionId, NotationId>,
    override val capo: Int? = null,
) : Track {
    override val trackType get() = TrackType.Chords
}

/**
 * The [notes] of a chord notation, those before its [downbeat] a pickup that sounds at the end of the measure before it.
 * Its chords are played as [strum], or each held for its length when `null`.
 */
@Serializable
data class Progression(
    override val notationId: NotationId,
    override val name: String?,
    val notes: List<ChordNote>,
    override val downbeat: Beats = Beats(0),
    override val measuresPerLine: Int = 4,
    override val dynamic: Dynamic = Dynamic.MezzoForte,
    val strum: StrumPattern? = null,
) : Notation {
    override val length get() = Beats(notes.sumOf { it.beats.ticks } - downbeat.ticks)
    override val trackType get() = TrackType.Chords
}

/** A [chord] held for [beats], or a rest when [chord] is `null`. */
@Serializable
data class ChordNote(
    val chord: Chord?,
    val beats: Beats,
)

/**
 * This progression with [stroke] in slot [slot] of its strum, or of one of [slotCount] slots when it has none. A strum
 * left without a stroke is removed.
 */
fun Progression.withStroke(slot: Int, stroke: StrumStroke?, slotCount: Int): Progression {
    val strokes = (strum?.strokes ?: List(slotCount) { null }).mapIndexed { index, it -> if (index == slot) stroke else it }
    return copy(strum = if (strokes.all { it == null }) null else StrumPattern(strokes))
}

/** The rest straight before the note at [notePosition], however many rests it is written as. */
fun Progression.restBeforeOf(notePosition: Int) =
    Beats(indexOfNote(notePosition)?.let { restsBeforeOf(it) }.orEmpty().sumOf { notes[it].beats.ticks })

/** The rest straight after the note at [notePosition], however many rests it is written as. */
fun Progression.restAfterOf(notePosition: Int) =
    Beats(indexOfNote(notePosition)?.let { restsAfterOf(it) }.orEmpty().sumOf { notes[it].beats.ticks })

/** This progression with the note at [notePosition] holding [chord]. */
fun Progression.rechordNote(notePosition: Int, chord: Chord): Progression {
    val index = indexOfNote(notePosition) ?: return this
    return copy(notes = notes.toMutableList().also { it[index] = it[index].copy(chord = chord) })
}

/**
 * This progression with the note at [notePosition] moved [ticks] later, or earlier when negative, as far as the rests
 * beside it allow.
 */
fun Progression.shiftNote(notePosition: Int, ticks: Int): Progression {
    val index = indexOfNote(notePosition) ?: return this
    val before = restBeforeOf(notePosition).ticks
    val shift = ticks.coerceIn(-before, restAfterOf(notePosition).ticks)
    return withNotePlaced(index, before + shift, notes[index].beats.ticks)
}

/**
 * This progression with the note at [notePosition] [beats] long, unchanged when the rest after it has no room for that.
 */
fun Progression.resizeNote(notePosition: Int, beats: Beats): Progression {
    val index = indexOfNote(notePosition) ?: return this
    return withNotePlaced(index, restBeforeOf(notePosition).ticks, beats.ticks)
}

/** The rest left from [tick] ticks after this progression's first note to where its rests end, none outside a rest. */
fun Progression.restBeatsAt(tick: Int): Beats {
    val starts = startsOf()
    val index = indexAt(starts, tick)?.takeIf { notes[it].chord == null } ?: return Beats(0)
    return Beats(starts[(restsAfterOf(index).lastOrNull() ?: index) + 1] - tick)
}

/** Where the rests holding [tick] ticks after this progression's first note begin, `null` outside a rest. */
fun Progression.restStartAt(tick: Int): Int? {
    val starts = startsOf()
    val index = indexAt(starts, tick)?.takeIf { notes[it].chord == null } ?: return null
    return starts[restsBeforeOf(index).lastOrNull() ?: index]
}

/**
 * This progression with a note holding [chord] [beats] long placed [tick] ticks from its first note, in the rest there,
 * cut short where the rest ends. Unchanged when no rest holds [tick].
 */
fun Progression.addNote(tick: Int, beats: Beats, chord: Chord): Progression {
    val left = restBeatsAt(tick).ticks
    if (left <= 0 || beats.ticks <= 0) return this
    val starts = startsOf()
    val index = indexAt(starts, tick) ?: return this
    val first = restsBeforeOf(index).lastOrNull() ?: index
    val last = restsAfterOf(index).lastOrNull() ?: index
    val length = beats.ticks.coerceAtMost(left)
    val placed = listOfNotNull(
        ChordNote(null, Beats(tick - starts[first])).takeIf { tick > starts[first] },
        ChordNote(chord, Beats(length)),
        ChordNote(null, Beats(left - length)).takeIf { length < left },
    )
    return copy(notes = notes.subList(0, first) + placed + notes.subList(last + 1, notes.size))
}

/** This progression with its pickup filled out with rest to [beats], unchanged when it already reaches them. */
fun Progression.withPickupBeats(beats: Beats): Progression {
    val added = beats.ticks - downbeat.ticks
    if (added <= 0) return this
    return copy(notes = listOf(ChordNote(null, Beats(added))) + notes, downbeat = beats)
}

/** This progression with the rests that lead its pickup dropped, its downbeat moved in to match. */
fun Progression.trimmedPickup(): Progression {
    // whole rests before the downbeat go, and one that crosses it keeps only its part after it
    var dropped = 0
    var index = 0
    while (true) {
        val note = notes.getOrNull(index)?.takeIf { it.chord == null && dropped + it.beats.ticks <= downbeat.ticks }
            ?: break
        dropped += note.beats.ticks
        index++
    }
    val kept = notes.drop(index).toMutableList()
    val crossing = kept.firstOrNull()?.takeIf { it.chord == null }
    val cut = if (crossing != null) downbeat.ticks - dropped else 0
    if (crossing != null && cut > 0) kept[0] = crossing.copy(beats = Beats(crossing.beats.ticks - cut))
    if (dropped + cut == 0) return this
    return copy(notes = kept, downbeat = Beats(downbeat.ticks - dropped - cut))
}

/** This progression with the note at [notePosition] made a rest, joined with the rests beside it. */
fun Progression.removeNote(notePosition: Int): Progression {
    val index = indexOfNote(notePosition) ?: return this
    val first = restsBeforeOf(index).lastOrNull() ?: index
    val last = restsAfterOf(index).lastOrNull() ?: index
    val rest = ChordNote(null, Beats(notes.subList(first, last + 1).sumOf { it.beats.ticks }))
    return copy(notes = notes.subList(0, first) + rest + notes.subList(last + 1, notes.size))
}

/**
 * This progression with a [measure] of rest at its end, after filling a last measure that falls short, so every measure
 * it adds is whole.
 */
fun Progression.addMeasure(measure: Beats): Progression {
    val short = length.ticks.mod(measure.ticks)
    val ticks = measure.ticks + if (short > 0) measure.ticks - short else 0
    val last = notes.lastOrNull()
    return if (last != null && last.chord == null) {
        copy(notes = notes.dropLast(1) + last.copy(beats = Beats(last.beats.ticks + ticks)))
    } else {
        copy(notes = notes + ChordNote(null, Beats(ticks)))
    }
}

/** This progression without its last measure of [measure], whole or short, unchanged unless that measure is all rest. */
fun Progression.removeMeasure(measure: Beats): Progression {
    if (!isLastMeasureEmpty(measure)) return this
    val lastStart = lastMeasureStartOf(measure) ?: return this
    val starts = startsOf()
    val index = indexAt(starts, lastStart) ?: return this
    val first = restsBeforeOf(index).lastOrNull() ?: index
    val kept = lastStart - starts[first]
    return copy(notes = notes.subList(0, first) + listOfNotNull(ChordNote(null, Beats(kept)).takeIf { kept > 0 }))
}

/** Whether this progression has a measure of [measure] past its downbeat, its last one all rest. */
fun Progression.isLastMeasureEmpty(measure: Beats): Boolean {
    val lastStart = lastMeasureStartOf(measure) ?: return false
    return restBeatsAt(lastStart).ticks == startsOf().last() - lastStart
}

/**
 * This progression with the note at [index] [length] ticks long, [offset] ticks into the room of it and the rests beside
 * it, which become a rest before it and a rest after it, each left out when empty. Unchanged for a placement outside
 * the room.
 */
private fun Progression.withNotePlaced(index: Int, offset: Int, length: Int): Progression {
    val note = notes[index]
    val restsBefore = restsBeforeOf(index)
    val restsAfter = restsAfterOf(index)
    val room = (restsBefore + restsAfter).sumOf { notes[it].beats.ticks } + note.beats.ticks
    if (offset < 0 || length <= 0 || offset + length > room) return this
    val placed = listOfNotNull(
        ChordNote(null, Beats(offset)).takeIf { offset > 0 },
        note.copy(beats = Beats(length)),
        ChordNote(null, Beats(room - offset - length)).takeIf { offset + length < room },
    )
    val start = restsBefore.lastOrNull() ?: index
    val end = (restsAfter.lastOrNull() ?: index) + 1
    return copy(notes = notes.subList(0, start) + placed + notes.subList(end, notes.size))
}

/** The tick each of [Progression.notes] starts at, and last where the progression ends. */
private fun Progression.startsOf() = notes.runningFold(0) { start, note -> start + note.beats.ticks }

/** The index in [Progression.notes] of what sounds or rests at [tick], given the [starts] of [Progression.startsOf]. */
private fun Progression.indexAt(starts: List<Int>, tick: Int) =
    notes.indices.firstOrNull { tick >= starts[it] && tick < starts[it + 1] }

/** The index in [Progression.notes] of the note at [notePosition], counted among the notes but not the rests. */
private fun Progression.indexOfNote(notePosition: Int) =
    notes.indices.filter { notes[it].chord != null }.getOrNull(notePosition)

/** The indices of the rests straight before the note at [index], nearest first. */
private fun Progression.restsBeforeOf(index: Int) = (index - 1 downTo 0).takeWhile { notes[it].chord == null }

/** The indices of the rests straight after the note at [index], nearest first. */
private fun Progression.restsAfterOf(index: Int) = (index + 1 until notes.size).takeWhile { notes[it].chord == null }
