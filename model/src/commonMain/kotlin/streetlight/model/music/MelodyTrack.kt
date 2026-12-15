package streetlight.model.music

import kampfire.model.Labeled
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import kotlin.jvm.JvmInline

/**
 * A melody track sounded by [instrument], a single line of notes, sung with the lyric track [lyricsId], or the first of its
 * music when `null`.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class MelodyTrack(
    override val trackId: TrackId,
    override val musicId: MusicId,
    override val name: String,
    override val notations: List<Phrase>,
    override val arrangements: List<Arrangement>,
    override val sections: Map<SectionId, NotationId>,
    override val capo: Int? = null,
    val lyricsId: TrackId? = null,
    // tracks saved before its rename hold it as melodyType
    @JsonNames("melodyType") val instrument: MelodyInstrument = MelodyInstrument.Vocal,
) : Track {
    override val trackType get() = TrackType.Melody
}

/** What sounds a melody track's line: a voice, or a bass. */
@Serializable
enum class MelodyInstrument : Labeled {
    Vocal, Bass;

    override val label get() = name
}

/** The [notes] of a melody notation, those before its [downbeat] a pickup that sounds at the end of the measure before it. */
@Serializable
data class Phrase(
    override val notationId: NotationId,
    override val name: String?,
    val notes: List<MelodyNote>,
    override val downbeat: Beats = Beats(0),
    override val measuresPerLine: Int = 4,
    override val dynamic: Dynamic = Dynamic.MezzoForte,
) : Notation {
    override val length get() = Beats(notes.sumOf { it.beats.ticks } - downbeat.ticks)
    override val trackType get() = TrackType.Melody
    override val articulation get() = Articulation.Normal
}

/**
 * A note at [interval] held for [beats], or a rest when [interval] is `null`, played with [articulation] in place of its
 * phrase's when it has one.
 */
@Serializable
data class MelodyNote(
    val interval: Interval?,
    val beats: Beats,
    val articulation: Articulation? = null,
)

/** A pitch counted in [semitones] from the tonic of the song's key in the octave from middle C. */
@JvmInline @Serializable
value class Interval(val semitones: Int) {
    /** The MIDI number of this interval in [key], where middle C is 60. */
    fun toMidi(key: Key) = MIDDLE_C_MIDI + key.tonic.value + semitones

    companion object {
        /** The interval of the MIDI number [midi] in [key]. */
        fun ofMidi(midi: Int, key: Key) = Interval(midi - MIDDLE_C_MIDI - key.tonic.value)
    }
}

/** The rest straight before the note at [notePosition], however many rests it is written as. */
fun Phrase.restBeforeOf(notePosition: Int) =
    Beats(indexOfNote(notePosition)?.let { restsBeforeOf(it) }.orEmpty().sumOf { notes[it].beats.ticks })

/** The rest straight after the note at [notePosition], however many rests it is written as. */
fun Phrase.restAfterOf(notePosition: Int) =
    Beats(indexOfNote(notePosition)?.let { restsAfterOf(it) }.orEmpty().sumOf { notes[it].beats.ticks })

/** This phrase with the note at [notePosition] at [interval]. */
fun Phrase.repitchNote(notePosition: Int, interval: Interval): Phrase {
    val index = indexOfNote(notePosition) ?: return this
    return copy(notes = notes.toMutableList().also { it[index] = it[index].copy(interval = interval) })
}

/**
 * This phrase with the note at [notePosition] moved [ticks] later, or earlier when negative, as far as the rests beside
 * it allow.
 */
fun Phrase.shiftNote(notePosition: Int, ticks: Int): Phrase {
    val index = indexOfNote(notePosition) ?: return this
    val before = restBeforeOf(notePosition).ticks
    val shift = ticks.coerceIn(-before, restAfterOf(notePosition).ticks)
    return withNotePlaced(index, before + shift, notes[index].beats.ticks)
}

/** This phrase with the note at [notePosition] [beats] long, unchanged when the rest after it has no room for that. */
fun Phrase.resizeNote(notePosition: Int, beats: Beats): Phrase {
    val index = indexOfNote(notePosition) ?: return this
    return withNotePlaced(index, restBeforeOf(notePosition).ticks, beats.ticks)
}

/** The rest left from [tick] ticks after this phrase's first note to where its rests end, none outside a rest. */
fun Phrase.restBeatsAt(tick: Int): Beats {
    val starts = startsOf()
    val index = indexAt(starts, tick)?.takeIf { notes[it].interval == null } ?: return Beats(0)
    return Beats(starts[(restsAfterOf(index).lastOrNull() ?: index) + 1] - tick)
}

/** Where the rests holding [tick] ticks after this phrase's first note begin, `null` outside a rest. */
fun Phrase.restStartAt(tick: Int): Int? {
    val starts = startsOf()
    val index = indexAt(starts, tick)?.takeIf { notes[it].interval == null } ?: return null
    return starts[restsBeforeOf(index).lastOrNull() ?: index]
}

/**
 * This phrase with a note at [interval] [beats] long placed [tick] ticks from its first note, in the rest there, cut
 * short where the rest ends. Unchanged when no rest holds [tick].
 */
fun Phrase.addNote(tick: Int, beats: Beats, interval: Interval): Phrase {
    val left = restBeatsAt(tick).ticks
    if (left <= 0 || beats.ticks <= 0) return this
    val starts = startsOf()
    val index = indexAt(starts, tick) ?: return this
    val first = restsBeforeOf(index).lastOrNull() ?: index
    val last = restsAfterOf(index).lastOrNull() ?: index
    val length = beats.ticks.coerceAtMost(left)
    val placed = listOfNotNull(
        MelodyNote(null, Beats(tick - starts[first])).takeIf { tick > starts[first] },
        MelodyNote(interval, Beats(length)),
        MelodyNote(null, Beats(left - length)).takeIf { length < left },
    )
    return copy(notes = notes.subList(0, first) + placed + notes.subList(last + 1, notes.size))
}

/** This phrase with its pickup filled out with rest to [beats], unchanged when it already reaches them. */
fun Phrase.withPickupBeats(beats: Beats): Phrase {
    val added = beats.ticks - downbeat.ticks
    if (added <= 0) return this
    return copy(notes = listOf(MelodyNote(null, Beats(added))) + notes, downbeat = beats)
}

/** This phrase with the rests that lead its pickup dropped, its downbeat moved in to match. */
fun Phrase.trimmedPickup(): Phrase {
    // whole rests before the downbeat go, and one that crosses it keeps only its part after it
    var dropped = 0
    var index = 0
    while (true) {
        val note = notes.getOrNull(index)?.takeIf { it.interval == null && dropped + it.beats.ticks <= downbeat.ticks }
            ?: break
        dropped += note.beats.ticks
        index++
    }
    val kept = notes.drop(index).toMutableList()
    val crossing = kept.firstOrNull()?.takeIf { it.interval == null }
    val cut = if (crossing != null) downbeat.ticks - dropped else 0
    if (crossing != null && cut > 0) kept[0] = crossing.copy(beats = Beats(crossing.beats.ticks - cut))
    if (dropped + cut == 0) return this
    return copy(notes = kept, downbeat = Beats(downbeat.ticks - dropped - cut))
}

/** This phrase with the note at [notePosition] made a rest, joined with the rests beside it. */
fun Phrase.removeNote(notePosition: Int): Phrase {
    val index = indexOfNote(notePosition) ?: return this
    val first = restsBeforeOf(index).lastOrNull() ?: index
    val last = restsAfterOf(index).lastOrNull() ?: index
    val rest = MelodyNote(null, Beats(notes.subList(first, last + 1).sumOf { it.beats.ticks }))
    return copy(notes = notes.subList(0, first) + rest + notes.subList(last + 1, notes.size))
}

/**
 * This phrase with a [measure] of rest at its end, after filling a last measure that falls short, so every measure it
 * adds is whole.
 */
fun Phrase.addMeasure(measure: Beats): Phrase {
    val short = length.ticks.mod(measure.ticks)
    val ticks = measure.ticks + if (short > 0) measure.ticks - short else 0
    val last = notes.lastOrNull()
    return if (last != null && last.interval == null) {
        copy(notes = notes.dropLast(1) + last.copy(beats = Beats(last.beats.ticks + ticks)))
    } else {
        copy(notes = notes + MelodyNote(null, Beats(ticks)))
    }
}

/** This phrase without its last measure of [measure], whole or short, unchanged unless that measure is all rest. */
fun Phrase.removeMeasure(measure: Beats): Phrase {
    if (!isLastMeasureEmpty(measure)) return this
    val lastStart = lastMeasureStartOf(measure) ?: return this
    val starts = startsOf()
    val index = indexAt(starts, lastStart) ?: return this
    val first = restsBeforeOf(index).lastOrNull() ?: index
    val kept = lastStart - starts[first]
    return copy(notes = notes.subList(0, first) + listOfNotNull(MelodyNote(null, Beats(kept)).takeIf { kept > 0 }))
}

/** Whether this phrase has a measure of [measure] past its downbeat, its last one all rest. */
fun Phrase.isLastMeasureEmpty(measure: Beats): Boolean {
    val lastStart = lastMeasureStartOf(measure) ?: return false
    return restBeatsAt(lastStart).ticks == startsOf().last() - lastStart
}

/**
 * This phrase with the note at [index] [length] ticks long, [offset] ticks into the room of it and the rests beside
 * it, which become a rest before it and a rest after it, each left out when empty. Unchanged for a placement outside
 * the room.
 */
private fun Phrase.withNotePlaced(index: Int, offset: Int, length: Int): Phrase {
    val note = notes[index]
    val restsBefore = restsBeforeOf(index)
    val restsAfter = restsAfterOf(index)
    val room = (restsBefore + restsAfter).sumOf { notes[it].beats.ticks } + note.beats.ticks
    if (offset < 0 || length <= 0 || offset + length > room) return this
    val placed = listOfNotNull(
        MelodyNote(null, Beats(offset)).takeIf { offset > 0 },
        note.copy(beats = Beats(length)),
        MelodyNote(null, Beats(room - offset - length)).takeIf { offset + length < room },
    )
    val start = restsBefore.lastOrNull() ?: index
    val end = (restsAfter.lastOrNull() ?: index) + 1
    return copy(notes = notes.subList(0, start) + placed + notes.subList(end, notes.size))
}

/** The tick each of [Phrase.notes] starts at, and last where the phrase ends. */
private fun Phrase.startsOf() = notes.runningFold(0) { start, note -> start + note.beats.ticks }

/** The index in [Phrase.notes] of what sounds or rests at [tick], given the [starts] of [Phrase.startsOf]. */
private fun Phrase.indexAt(starts: List<Int>, tick: Int) =
    notes.indices.firstOrNull { tick >= starts[it] && tick < starts[it + 1] }

/** The index in [Phrase.notes] of the note at [notePosition], counted among the notes but not the rests. */
private fun Phrase.indexOfNote(notePosition: Int) =
    notes.indices.filter { notes[it].interval != null }.getOrNull(notePosition)

/** The indices of the rests straight before the note at [index], nearest first. */
private fun Phrase.restsBeforeOf(index: Int) = (index - 1 downTo 0).takeWhile { notes[it].interval == null }

/** The indices of the rests straight after the note at [index], nearest first. */
private fun Phrase.restsAfterOf(index: Int) = (index + 1 until notes.size).takeWhile { notes[it].interval == null }

private const val MIDDLE_C_MIDI = 60
