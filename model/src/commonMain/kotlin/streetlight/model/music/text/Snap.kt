package streetlight.model.music.text

import kampfire.model.Labeled
import kotlinx.serialization.Serializable
import streetlight.model.music.Beats
import streetlight.model.music.Key
import kotlin.math.roundToInt

/** The pitches a note placed or moved lands on. */
@Serializable
enum class PitchSnap(override val label: String) : Labeled {
    Scale("Scale"),
    Semitone("Semitone"),
}

/** The grid a note placed or moved lands on along time, [beats] apart. */
@Serializable
enum class TimeSnap(override val label: String, val beats: Beats) : Labeled {
    Sixteenth("Sixteenth", Beats(Beats.TICKS_PER_BEAT / 4)),
    Eighth("Eighth", Beats(Beats.TICKS_PER_BEAT / 2)),
    Quarter("Quarter", Beats(Beats.TICKS_PER_BEAT)),
}

/** The key nearest [midi] that [snap] allows in this key. */
fun Key.snapMidi(midi: Double, snap: PitchSnap) = when (snap) {
    PitchSnap.Scale -> scaleMidiNear(midi)
    PitchSnap.Semitone -> midi.roundToInt()
}
