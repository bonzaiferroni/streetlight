package streetlight.model.music

import kotlinx.serialization.Serializable

/** A chord, its [root] and [bass] counted in semitones above the tonic of the song's key. */
@Serializable
data class Chord(
    val root: Chroma,
    val quality: ChordQuality,
    val seventh: Seventh?,
    val extension: Extension?,
    val alterations: Set<Alteration>,
    val additions: Set<Addition>,
    val bass: Chroma?,
)

/** The quality of a chord, with its letter and degree notation. */
enum class ChordQuality(val letterNotation: String, val symbolNotation: String) {
    Major("maj", ""),        // C, D, E… (default, often no suffix)
    Minor("m", "-"),         // Cm, Dm, etc.
    Diminished("dim", "°"),  // Cdim or C°
    Augmented("aug", "+"),   // Caug or C+
    Sus2("sus2", "sus2"),
    Sus4("sus4", "sus4");
}

enum class Seventh {
    Minor,      // ♭7, as in C7 and Cm7
    Major,      // Cmaj7, Cm(maj7)
    Diminished, // C°7
}

/** The highest extension; it implies those below it, so C13 carries the 9 and 11. */
enum class Extension {
    Ninth,
    Eleventh,
    Thirteenth,
}

enum class Alteration {
    Flat5,
    Sharp5,
    Flat9,
    Sharp9,
    Sharp11,
    Flat13,
}

/** Tones added without implying a seventh. */
enum class Addition {
    Sixth,
    Ninth,
    Eleventh,
}

/** The MIDI numbers of the root, third, fifth and seventh of the chord in [key], rooted below middle C. */
fun Chord.toMidi(key: Key): List<Int> {
    val root = CHORD_ROOT_MIDI + (key.tonic.value + root.value).mod(12)
    return toneSemitones.map { root + it }
}

/**
 * The MIDI numbers a guitar in standard tuning sounds for the chord in [key], one for each string it strums, lowest
 * first. The lowest is the chord's bass, or its root without one, and each string above it is fretted near the nut.
 */
fun Chord.toGuitarMidi(key: Key): List<Int> {
    val tones = toneSemitones.map { (key.tonic.value + root.value + it).mod(12) }
    val fifth = tones[2]
    // a seventh chord may go without its fifth
    val neededTones = if (seventh == null) tones else tones - fifth
    val fifthReach = if (seventh == null) STRING_REACH + 1 else STRING_REACH
    val bassPitch = key.tonic.value + (bass ?: root).value
    val midis = mutableListOf(GUITAR_STRINGS.first() + (bassPitch - GUITAR_STRINGS.first()).mod(12))
    GUITAR_STRINGS.filter { it > midis.first() }.forEach { openMidi ->
        val lowest = maxOf(openMidi, midis.last() + 1)
        fun midiOf(tone: Int) = lowest + (tone - lowest).mod(12)
        val missingMidi = neededTones.filter { tone -> midis.none { it.mod(12) == tone } }.minOfOrNull { midiOf(it) }
        val midi = when {
            // a third this low muddies the chord
            midis.size == 1 && midiOf(fifth) - openMidi <= fifthReach -> midiOf(fifth)
            missingMidi != null && missingMidi - openMidi <= STRING_REACH -> missingMidi
            else -> tones.minOf { midiOf(it) }
        }
        midis.add(midi)
    }
    return midis
}

/** The semitones of the root, third, fifth and seventh of this chord above its root. */
private val Chord.toneSemitones: List<Int> get() {
    val third = when (quality) {
        ChordQuality.Minor, ChordQuality.Diminished -> 3
        ChordQuality.Major, ChordQuality.Augmented -> 4
        ChordQuality.Sus2 -> 2
        ChordQuality.Sus4 -> 5
    }
    val fifth = when (quality) {
        ChordQuality.Diminished -> 6
        ChordQuality.Augmented -> 8
        else -> 7
    }
    val seventh = when (seventh) {
        Seventh.Minor -> 10
        Seventh.Major -> 11
        Seventh.Diminished -> 9
        null -> null
    }
    return listOfNotNull(0, third, fifth, seventh)
}

private const val CHORD_ROOT_MIDI = 48

/** The MIDI numbers of the open strings of a guitar in standard tuning. */
private val GUITAR_STRINGS = listOf(40, 45, 50, 55, 59, 64)

/** The highest fret a string is held at to reach a tone the chord still misses. */
private const val STRING_REACH = 3
