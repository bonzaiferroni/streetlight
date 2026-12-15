package streetlight.model.music.text

import streetlight.model.music.Key

/**
 * The semitones the signature of this key raises each letter, negative for a flat: the fewest sharps or flats that
 * spell its scale, and sharps where they are as few.
 */
internal fun signatureOf(key: Key): Map<Diatonic, Int> {
    // each fifth above C adds a sharp, and each below it a flat
    val fifths = (key.majorTonic.value * 7).mod(12)
    val sharps = if (fifths <= 6) SHARP_ORDER.take(fifths) else emptyList()
    val flats = if (fifths > 6) SHARP_ORDER.asReversed().take(12 - fifths) else emptyList()
    return Diatonic.entries.associateWith { if (it in sharps) 1 else if (it in flats) -1 else 0 }
}

/** The letters in the order sharps are added to a signature, flats taking them from the end. */
private val SHARP_ORDER =
    listOf(Diatonic.Fa, Diatonic.Do, Diatonic.So, Diatonic.Re, Diatonic.La, Diatonic.Mi, Diatonic.Ti)
