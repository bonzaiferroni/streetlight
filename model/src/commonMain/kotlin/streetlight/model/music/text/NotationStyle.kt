package streetlight.model.music.text

import kampfire.model.Labeled
import kotlinx.serialization.Serializable
import streetlight.model.data.ChordLegacy
import streetlight.model.music.Beats
import streetlight.model.music.Key

/** The style pitches and chords are written in. */
@Serializable
enum class NotationStyle(override val label: String): Labeled {
    Letters("Letters"),
    Degrees("Degrees"),
}

/** [pitch] written in [style], relative to [rootPitch]. */
fun notationOf(
    pitch: Int,
    rootPitch: Int,
    style: NotationStyle = NotationStyle.Letters
) = when (style) {
    NotationStyle.Letters -> Chromatic.ofPitch(pitch).label
    NotationStyle.Degrees -> {
        val chromatic = Chromatic.ofPitch(pitch)
        if (chromatic.isSharp) "${chromatic.diatonic.degree}#"
        else chromatic.diatonic.degree.toString()
    }
}

/** The note at [midi] written in [style] in this key: its letter, or its degree counted from the major tonic. */
fun Key.noteStatusText(midi: Int, style: NotationStyle) = when (style) {
    NotationStyle.Letters -> Chromatic.ofPitch(midi).label
    NotationStyle.Degrees -> writeDegree(midi - majorTonic.value)
}

/** These beats as the fraction of [measure] they fill, in lowest terms: `1` for the whole measure, `3/4`, `1/16`. */
fun Beats.measureFractionText(measure: Beats): String {
    val divisor = gcd(ticks, measure.ticks).coerceAtLeast(1)
    val denominator = measure.ticks / divisor
    return if (denominator == 1) "${ticks / divisor}" else "${ticks / divisor}/$denominator"
}

/** [chord] written in [style], relative to [rootPitch]. */
fun notationOf(
    chord: ChordLegacy,
    rootPitch: Int = 60,
    style: NotationStyle = NotationStyle.Letters
) = when (style) {
    NotationStyle.Letters -> letterNotationOf(chord, rootPitch)
    NotationStyle.Degrees -> degreeNotationOf(chord, rootPitch)
}

/** [chord] written with letters, as "C#m7/E". */
fun letterNotationOf(chord: ChordLegacy, rootPitch: Int) = buildString {
    val chromatic = Chromatic.ofPitch(chord.pitch + rootPitch)
    append(chromatic.label)
    chord.quality?.let { append(it.letterNotation) }
    chord.extension?.let { append(it.notation) }
    chord.slash?.let { slash ->
        append('/')
        val slashChromatic = Chromatic.ofPitch(slash + rootPitch)
        append(slashChromatic.label)
    }
}

/** [chord] written with scale degrees. */
fun degreeNotationOf(chord: ChordLegacy, rootPitch: Int) = buildString {
    val chromatic = Chromatic.ofPitch(chord.pitch + rootPitch)
    append(chromatic.diatonic.degree)
    if (chromatic.isSharp) append("#")
    chord.quality?.let { append(it.symbolNotation) }
    chord.extension?.let { append(it.notation) }
    chord.slash?.let { slash ->
        append('/')
        val slashChromatic = Chromatic.ofPitch(slash + rootPitch)
        append(slashChromatic.diatonic.degree)
        if (slashChromatic.isSharp) append("#")
    }
}

/** The pitch [text] names in [style], or `null`. */
fun pitchOf(text: String, style: NotationStyle): Int? {
    val firstChar = text.getOrNull(0) ?: return null
    val pitch = when (style) {
        NotationStyle.Letters -> Diatonic.entries.firstOrNull { it.letter.equals(firstChar, true) }?.pitch
        NotationStyle.Degrees -> Diatonic.entries.firstOrNull { it.degree.toString()[0].equals(firstChar, true) }?.pitch
    } ?: return null
    val secondChar = text.getOrNull(1)
    return if (secondChar != null && secondChar == '#') {
        pitch + 1
    } else {
        pitch
    }
}