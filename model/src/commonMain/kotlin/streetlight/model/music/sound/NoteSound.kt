package streetlight.model.music.sound

/** The sounding model of an instrument, with the settings that shape its notes. */
sealed interface NoteSound

/** A sound that rings from its strike on its own, and fades over [releaseSeconds] once its note is let go. */
sealed interface RingingSound : NoteSound {
    val releaseSeconds: Double
}

/**
 * A plucked string. The A below middle C rings for [sustainSeconds] and its brightness for [highsSeconds], higher notes
 * for less. The pick is brighter for a higher [pickHertz], and lands at [pickPlace], a share of the string's length from
 * its bridge. [pickNoise] runs from a clean pluck at 0 to a scratch at 1, and [body] from a solid body at 0 to a hollow
 * one. The note takes [bloomSeconds] to speak, at once for 0.
 */
data class StringSound(
    val sustainSeconds: Double,
    val highsSeconds: Double,
    val pickHertz: Double,
    val pickPlace: Double,
    val pickNoise: Double,
    val body: Double,
    override val releaseSeconds: Double,
    val bloomSeconds: Double = 0.0,
) : RingingSound

/**
 * A string struck by a hammer. Middle C rings for [sustainSeconds], higher notes for less, and highs fade sooner for a
 * greater [highsFade]. The hammer is harder for a higher [hammerHertz], takes [bloomSeconds] to speak, and thumps by
 * [knock]. The strings of a note lie about [detuneCents] apart, and [stiffness] runs from pure at 0 to bell-like.
 *
 * Below mezzo-forte the hammer, sustain and detune move toward [softHammer], [softSustain] and [softDetune] times their
 * own, reached at the softest strike, each 1 for a sound that keeps them.
 */
data class HammerSound(
    val sustainSeconds: Double,
    val highsFade: Double,
    val hammerHertz: Double,
    val bloomSeconds: Double,
    val knock: Double,
    val detuneCents: Double,
    val stiffness: Double,
    override val releaseSeconds: Double,
    val softHammer: Double = 1.0,
    val softSustain: Double = 1.0,
    val softDetune: Double = 1.0,
) : RingingSound

/** A plain tone, held steady for the length of its note. */
data object ToneSound : NoteSound
