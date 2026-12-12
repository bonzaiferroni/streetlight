package streetlight.model.music.text

import streetlight.model.music.Key
import kotlin.math.abs
import kotlin.math.roundToInt

/** The twelve pitches of the chromatic scale. */
enum class Chromatic(val pitch: Int, val label: String, val diatonic: Diatonic, val isSharp: Boolean) {
    Do(0, "C", Diatonic.Do, false),
    Di(1, "C#", Diatonic.Do, true),
    Re(2, "D", Diatonic.Re, false),
    Ri(3, "D#", Diatonic.Re, true),
    Mi(4, "E", Diatonic.Mi, false),
    Fa(5, "F", Diatonic.Fa, false),
    Fi(6, "F#", Diatonic.Fa, true),
    Sol(7, "G", Diatonic.So, false),
    Si(8, "G#", Diatonic.So, true),
    La(9, "A", Diatonic.La, false),
    Li(10, "A#", Diatonic.La, true),
    Ti(11, "B", Diatonic.Ti, false);

    companion object {
        fun ofPitch(pitch: Int): Chromatic {
            val size = entries.size
            val idx = ((pitch % size) + size) % size
            return entries[idx]
        }

        fun ofLabel(label: String) = entries.firstOrNull { it.label.equals(label, true) }
    }
}

// Do, Di, Re, Ri, Mi, Fa, Fi, Sol, Si, La, Li, Ti

/** This key as the music's text writes it, its tonic and mode, as `G Major`. */
val Key.label get() = "${Chromatic.ofPitch(tonic.value).label} ${mode.name}"

/** Whether [midi] is a tone of this key's scale. */
fun Key.isInScale(midi: Int) = !Chromatic.ofPitch(midi - majorTonic.value).isSharp

/** The tone of this key's scale nearest [midi], the lower where two are as near. */
fun Key.scaleMidiNear(midi: Double): Int {
    val nearest = midi.roundToInt()
    // the tones of a scale are never more than a whole step apart, so one lies within a semitone of the nearest key
    return (nearest - 1..nearest + 1)
        .filter { isInScale(it) }
        .minBy { abs(it - midi) }
}
