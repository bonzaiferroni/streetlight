package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import streetlight.model.music.ChordQuality
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Mode
import kotlin.math.abs

/** A chord heard on a beat: its [root], counted from C, and its [quality], major or minor. */
@Serializable
data class HeardChord(val root: Chroma, val quality: ChordQuality)

/**
 * The chord heard on each beat of [grid], read from [notes] in the likeliest [key]: each beat's treble matched against
 * the triads and sevenths, its bass against their roots, the chords of [key] favored, and a path through the beats that
 * changes chord only where the sound does. Each of [sections] is heard together with the sections of its group and
 * about its length, lined up by whole bars, so a chord the recording smudges once reads from its repeats.
 */
fun beatChordsOf(grid: BeatGrid, notes: NoteActivations, sections: List<ClipSection>, key: Key): List<HeardChord> {
    if (grid.beatSeconds.isEmpty()) return emptyList()
    val edges = beatEdgesOf(grid.beatSeconds)
    val treble = notes.chromaFrames(BASS_SPLIT..notes.notes.last).averagedBetween(edges, notes.timeline)
    val bass = notes.chromaFrames(notes.notes.first until BASS_SPLIT).averagedBetween(edges, notes.timeline)
    val prior = keyPriorOf(key)
    val spans = sections.ifEmpty { listOf(ClipSection(0, grid.beatSeconds.size, 0, SectionRole.Verse)) }
    return spans.flatMap { section ->
        val repeats = spans.filter { it != section && it.group == section.group && it.isAboutAsLong(section, grid) }
        val pooledTreble = pooled(treble, section, repeats, grid)
        val pooledBass = pooled(bass, section, repeats, grid)
        val emissions = pooledTreble.indices.map { beat ->
            val trebleUnit = unitOf(pooledTreble[beat])
            val bassUnit = unitOf(pooledBass[beat])
            DoubleArray(TEMPLATES.size) { index ->
                val template = TEMPLATES[index]
                (dotOf(trebleUnit, template.chroma) + BASS_WEIGHT * bassUnit[template.chord.root.value] + prior[index]) /
                    TEMPERATURE
            }
        }
        viterbiPathOf(emissions, STAY).map { TEMPLATES[it].chord }
    }
}

/** A chord's shape as [chroma] of unit length, standing for the major or minor [chord] it is heard as. */
private class ChordTemplate(val chord: HeardChord, val chroma: DoubleArray)

/** A chord's [intervals] above its root, heard as a chord of [quality]. */
private class ChordShape(val quality: ChordQuality, vararg val intervals: Int)

/** The triads, and the sevenths heard as the triads they hold: 7, maj7, m7 and m7♭5. */
private val SHAPES = listOf(
    ChordShape(ChordQuality.Major, 0, 4, 7),
    ChordShape(ChordQuality.Minor, 0, 3, 7),
    ChordShape(ChordQuality.Major, 0, 4, 7, 10),
    ChordShape(ChordQuality.Major, 0, 4, 7, 11),
    ChordShape(ChordQuality.Minor, 0, 3, 7, 10),
    ChordShape(ChordQuality.Minor, 0, 3, 6, 10),
)

/** Each shape on each root. */
private val TEMPLATES = (0 until PITCH_CLASSES).flatMap { root ->
    SHAPES.map { shape ->
        val chroma = DoubleArray(PITCH_CLASSES)
        shape.intervals.forEach { chroma[(root + it) % PITCH_CLASSES] = 1.0 }
        ChordTemplate(HeardChord(Chroma.of(root), shape.quality), unitOf(chroma))
    }
}

/** A bonus to each template whose chord belongs to [key]: the triads of a major scale, or of a minor one with its V. */
private fun keyPriorOf(key: Key): DoubleArray {
    val isMinor = key.mode == Mode.Minor
    val tonic = if (isMinor) key.tonic.value else key.majorTonic.value
    val chords = (if (isMinor) MINOR_CHORDS else MAJOR_CHORDS)
        .map { it.copy(root = Chroma.of(it.root.value + tonic)) }
        .toSet()
    return DoubleArray(TEMPLATES.size) { if (TEMPLATES[it].chord in chords) KEY_BONUS else 0.0 }
}

// the chords of a key on C: I ii iii IV V vi in major, i III iv v V VI VII in minor
private val MAJOR_CHORDS = listOf(major(0), minor(2), minor(4), major(5), major(7), minor(9))
private val MINOR_CHORDS = listOf(minor(0), major(3), minor(5), minor(7), major(7), major(8), major(10))

private fun major(root: Int) = HeardChord(Chroma.of(root), ChordQuality.Major)
private fun minor(root: Int) = HeardChord(Chroma.of(root), ChordQuality.Minor)

/** Whether this section lasts within a bar of [other] on [grid]. */
private fun ClipSection.isAboutAsLong(other: ClipSection, grid: BeatGrid) =
    abs((endBeat - startBeat) - (other.endBeat - other.startBeat)) <= grid.meter.beats

/**
 * The [beats] of [section] with those of each of [repeats] added, each repeat shifted by the whole bars, up to
 * [ALIGN_BARS], at which it best agrees with the section.
 */
private fun pooled(
    beats: List<DoubleArray>,
    section: ClipSection,
    repeats: List<ClipSection>,
    grid: BeatGrid,
): List<DoubleArray> {
    val own = beats.subList(section.startBeat, section.endBeat)
    val sums = own.map { it.copyOf() }
    for (repeat in repeats) {
        val other = beats.subList(repeat.startBeat, repeat.endBeat)
        val offset = barOffsetOf(own, other, grid.meter.beats)
        for (beat in sums.indices) {
            val at = beat + offset
            if (at in other.indices) for (pitchClass in 0 until PITCH_CLASSES) sums[beat][pitchClass] += other[at][pitchClass]
        }
    }
    return sums
}

/** The shift of [other] against [own], in beats, a whole number of bars within [ALIGN_BARS], where they agree best. */
private fun barOffsetOf(own: List<DoubleArray>, other: List<DoubleArray>, beatsPerBar: Int): Int {
    val offsets = (-ALIGN_BARS..ALIGN_BARS).map { it * beatsPerBar }
    return offsets.maxBy { offset ->
        val pairs = own.indices.filter { it + offset in other.indices }
        if (pairs.size < 2 * beatsPerBar) Double.NEGATIVE_INFINITY
        else pairs.sumOf { dotOf(unitOf(own[it]), unitOf(other[it + offset])) } / pairs.size
    }
}

// the midi note, E3, below which a note counts as bass
private const val BASS_SPLIT = 52
private const val BASS_WEIGHT = 0.25
private const val KEY_BONUS = 0.2

// the spread of fit that makes one chord e times likelier than another, and how surely a chord holds to the next beat;
// both low enough that a chord pushed ahead of the bar for two beats is heard
private const val TEMPERATURE = 0.05
private const val STAY = 0.5
private const val ALIGN_BARS = 2
