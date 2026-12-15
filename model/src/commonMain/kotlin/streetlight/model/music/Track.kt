package streetlight.model.music

import kampfire.model.Labeled
import koala.SvgFile
import koala.SvgPack
import koala.modifier.Pigment
import kotlinx.serialization.Serializable
import streetlight.model.music.sound.SynthInstrument
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

/**
 * A part of the music [musicId] played by a voice or instrument, known by its [trackId] and shown under its [name],
 * unique within its music: its [notations], its [arrangements] of notations into larger ones, and the notation or
 * arrangement it plays for each of the music's [sections].
 *
 * The track sounds [capo] semitones higher than written, or lower for a negative one, on top of the [Music.capo] of
 * its song.
 */
@Serializable
sealed interface Track: Labeled {
    val trackId: TrackId
    val musicId: MusicId
    val name: String
    val trackType: TrackType
    val notations: List<Notation>
    val arrangements: List<Arrangement>
    val sections: Map<SectionId, NotationId>
    val capo: Int?

    override val label get() = name
}

/** The types of [Track], each with the [svg] and [pigment] that stand for it. */
enum class TrackType(val svg: SvgPack, val pigment: Pigment): Labeled {
    Chords(SvgFile.AcousticGuitar, Pigment.Gold),
    Melody(SvgFile.Music, Pigment.Blue),
    Lyrics(SvgFile.Microphone, Pigment.Coral),
    Drums(SvgFile.Drum, Pigment.Green),
    Poly(SvgFile.Piano, Pigment.Violet);

    override val label get() = name
}

/** The instrument that sounds this track's notes, `null` for a track with none to sound. */
val Track.synthInstrument: SynthInstrument? get() = when (this) {
    is ChordTrack -> SynthInstrument.Guitar
    is MelodyTrack -> when (instrument) {
        MelodyInstrument.Vocal -> SynthInstrument.Voice
        MelodyInstrument.Bass -> SynthInstrument.Bass
    }
    is PolyTrack -> when (instrument) {
        PolyInstrument.Piano -> SynthInstrument.Piano
        PolyInstrument.Keyboard -> SynthInstrument.Keyboard
        PolyInstrument.Guitar -> SynthInstrument.Guitar
    }
    is LyricTrack, is DrumTrack -> null
}

/** The identity of a track, which it keeps through a change of its name. */
@JvmInline @Serializable
value class TrackId(val value: Uuid) {
    override fun toString() = value.toString()
    companion object { fun random() = TrackId(Uuid.random()) }
}

/** The track name [base], or [base] with the first number after it that [held] leaves free, as `Melody 2`. */
fun freeTrackNameOf(base: String, held: Set<String>) = generateSequence(1) { it + 1 }
    .map { if (it == 1) base else "$base $it" }
    .first { it !in held }

/** This track named [name], with [arrangements], [sections] and [capo], and the notations it has. */
fun Track.copyTrack(
    name: String = this.name,
    arrangements: List<Arrangement> = this.arrangements,
    sections: Map<SectionId, NotationId> = this.sections,
    capo: Int? = this.capo,
): Track = when (this) {
    is ChordTrack -> copy(name = name, arrangements = arrangements, sections = sections, capo = capo)
    is MelodyTrack -> copy(name = name, arrangements = arrangements, sections = sections, capo = capo)
    is LyricTrack -> copy(name = name, arrangements = arrangements, sections = sections, capo = capo)
    is DrumTrack -> copy(name = name, arrangements = arrangements, sections = sections, capo = capo)
    is PolyTrack -> copy(name = name, arrangements = arrangements, sections = sections, capo = capo)
}

/**
 * This track with [notation] in place of its notation of the same id, or after its notations when it has none. A
 * notation of another track's type leaves the track as it is.
 */
fun Track.withNotation(notation: Notation): Track = when (this) {
    is ChordTrack -> (notation as? Progression)?.let { copy(notations = notations.withNotation(it)) }
    is MelodyTrack -> (notation as? Phrase)?.let { copy(notations = notations.withNotation(it)) }
    is LyricTrack -> (notation as? Stanza)?.let { copy(notations = notations.withNotation(it)) }
    is DrumTrack -> (notation as? Groove)?.let { copy(notations = notations.withNotation(it)) }
    is PolyTrack -> (notation as? Passage)?.let { copy(notations = notations.withNotation(it)) }
} ?: this

private fun <T : Notation> List<T>.withNotation(notation: T) =
    if (any { it.notationId == notation.notationId }) map { if (it.notationId == notation.notationId) notation else it }
    else this + notation

/** This track without its notation or arrangement [notationId], and without the sections it played. */
fun Track.withoutNotation(notationId: NotationId): Track = when (this) {
    is ChordTrack -> copy(notations = notations.filter { it.notationId != notationId })
    is MelodyTrack -> copy(notations = notations.filter { it.notationId != notationId })
    is LyricTrack -> copy(notations = notations.filter { it.notationId != notationId })
    is DrumTrack -> copy(notations = notations.filter { it.notationId != notationId })
    is PolyTrack -> copy(notations = notations.filter { it.notationId != notationId })
}.copyTrack(
    arrangements = arrangements.filter { it.notationId != notationId },
    sections = sections.filterValues { it != notationId },
)

/**
 * This track playing [notationId] for [section], after what it plays there already: a notation or unlocked arrangement
 * joins it in a new arrangement that belongs to the section, and the section's own arrangement takes it at its end.
 */
fun Track.withAddedNotation(section: Section, notationId: NotationId): Track {
    val sectionId = section.sectionId
    val notationNow = sections[sectionId] ?: return copyTrack(sections = sections + (sectionId to notationId))
    val locked = arrangements.firstOrNull { it.notationId == notationNow && it.sectionId == sectionId }
    if (locked != null) {
        val added = locked.copy(notations = locked.notations + notationId)
        return copyTrack(arrangements = arrangements.map { if (it == locked) added else it })
    }
    val arrangement = Arrangement(NotationId.random(), section.name, listOf(notationNow, notationId), sectionId = sectionId)
    return copyTrack(arrangements = arrangements + arrangement, sections = sections + (sectionId to arrangement.notationId))
}

/** This track playing nothing for the section [sectionId], without the arrangement that belongs to it. */
fun Track.withClearedSection(sectionId: SectionId): Track {
    val notationNow = sections[sectionId] ?: return this
    val locked = arrangements.firstOrNull { it.notationId == notationNow && it.sectionId == sectionId }
    return locked?.let { withoutNotation(it.notationId) } ?: copyTrack(sections = sections - sectionId)
}

/**
 * This track playing what it played for the section [from] for [to] instead, an arrangement that belongs to [from]
 * taking [to] and its name. A filled [to] leaves the track as it is.
 */
fun Track.withMovedSection(from: SectionId, to: Section): Track {
    val notationId = sections[from] ?: return this
    if (sections[to.sectionId] != null) return this
    val moved = arrangements.map {
        if (it.notationId == notationId && it.sectionId == from) it.copy(sectionId = to.sectionId, name = to.name) else it
    }
    return copyTrack(arrangements = moved, sections = sections - from + (to.sectionId to notationId))
}

/** An empty track of [trackType] in the music [musicId], named [name]. */
fun emptyTrackOf(trackType: TrackType, musicId: MusicId, name: String): Track {
    val trackId = TrackId.random()
    return when (trackType) {
        TrackType.Chords -> ChordTrack(trackId, musicId, name, emptyList(), emptyList(), emptyMap())
        TrackType.Melody -> MelodyTrack(trackId, musicId, name, emptyList(), emptyList(), emptyMap())
        TrackType.Lyrics -> LyricTrack(trackId, musicId, name, emptyList(), emptyList(), emptyMap())
        TrackType.Drums -> DrumTrack(trackId, musicId, name, emptyList(), emptyList(), emptyMap())
        TrackType.Poly -> PolyTrack(trackId, musicId, name, emptyList(), emptyList(), emptyMap())
    }
}

/** The name of a notation added to this track: none while it has no unnamed notation, else the next free part, as `Part 2`. */
fun Track.nextNotationName(): String? {
    if (notations.none { it.name == null }) return null
    val names = notations.mapNotNullTo(mutableSetOf()) { it.name }
    return generateSequence(2) { it + 1 }.map { "Part $it" }.first { it !in names }
}

/** This notation played at [dynamic], unchanged when its type has none. */
fun Notation.withDynamic(dynamic: Dynamic): Notation = when (this) {
    is Progression -> copy(dynamic = dynamic)
    is Phrase -> copy(dynamic = dynamic)
    is Passage -> copy(dynamic = dynamic)
    is Stanza, is Groove -> this
}

/** A notation [notationId] of this track's type named [name], holding nothing. */
fun Track.emptyNotationOf(notationId: NotationId, name: String?): Notation = when (this) {
    is ChordTrack -> Progression(notationId, name, emptyList())
    is MelodyTrack -> Phrase(notationId, name, emptyList())
    is LyricTrack -> Stanza(notationId, name, emptyList())
    is DrumTrack -> Groove(notationId, name, emptyList())
    is PolyTrack -> Passage(notationId, name, emptyList(), Beats(0))
}

/**
 * The name of the notation or arrangement [notationId] or track name
 */
fun Track.nameOf(notationId: NotationId) =
    notations.firstOrNull { it.notationId == notationId }?.let { it.name ?: name }
        ?: arrangements.firstOrNull { it.notationId == notationId }?.name
        ?: UNNAMED_SECTION

/** The sections of the music this track plays [notationId] for, in the order it states them. */
fun Track.sectionIdsOf(notationId: NotationId) = sections.filterValues { it == notationId }.keys.toList()

/**
 * The notations [notationId] stands for in this track, an arrangement resolved into the notations it holds in order,
 * or `null` when the track does not define it or its arrangement holds a cycle.
 */
fun Track.notationsOf(notationId: NotationId): List<Notation>? = notationsOf(notationId, emptySet())

private fun Track.notationsOf(notationId: NotationId, visited: Set<NotationId>): List<Notation>? {
    if (notationId in visited) return null
    notations.firstOrNull { it.notationId == notationId }?.let { return listOf(it) }
    val arrangement = arrangements.firstOrNull { it.notationId == notationId } ?: return null
    val list = arrangement.notations.flatMap { notationsOf(it, visited + notationId) ?: return null }
    return arrangement.repeats?.let { (1..it).flatMap { list } } ?: list
}

/**
 * The length of [notationId] in this track, each wait counted in measures of [time], or `null` when the track does not
 * define it or an arrangement holds itself.
 */
fun Track.lengthOf(notationId: NotationId, time: TimeSignature): Beats? = lengthOf(notationId, time, emptySet())

private fun Track.lengthOf(notationId: NotationId, time: TimeSignature, visited: Set<NotationId>): Beats? {
    if (notationId in visited) return null
    notations.firstOrNull { it.notationId == notationId }?.let { return it.length }
    val arrangement = arrangements.firstOrNull { it.notationId == notationId } ?: return null
    val held = arrangement.notations.sumOf { lengthOf(it, time, visited + notationId)?.ticks ?: return null }
    return Beats((arrangement.wait ?: 0) * time.measure.ticks + (arrangement.repeats ?: 1) * held)
}
