package streetlight.model.music.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertTrue

class NoteSoundTest {
    @Test
    fun `every instrument that rings plays in tune across its range`() {
        SynthInstrument.entries.forEach { instrument ->
            val sound = instrument.sound as? RingingSound ?: return@forEach
            for (midi in 28..88 step 5) {
                val samples = sound.renderNote(midi, strike = 0.6, seconds = 0.5, sampleRate = SAMPLE_RATE)
                val cents = centsOff(samples, hertzOf(midi))
                assertTrue(abs(cents) < MAX_CENTS, "$instrument should play $midi in tune, but it is $cents cents off")
            }
        }
    }
}

/** How far the pitch of [samples] lies from [hertz], in cents, read from how its phase drifts against a sine there. */
private fun centsOff(samples: FloatArray, hertz: Double): Double {
    val step = (DRIFT_SECONDS * SAMPLE_RATE).roundToInt()
    val start = SAMPLE_RATE / 10
    val drift = phaseAt(samples, start + step, hertz) - phaseAt(samples, start, hertz)
    val turns = drift / (2 * PI)
    val driftHertz = (turns - turns.roundToInt()) / (step.toDouble() / SAMPLE_RATE)
    return 1200 * log2(1 + driftHertz / hertz)
}

/** The phase of [samples] against a sine at [hertz], over a window from [start]. */
private fun phaseAt(samples: FloatArray, start: Int, hertz: Double): Double {
    val size = SAMPLE_RATE / 4
    var real = 0.0
    var imaginary = 0.0
    for (index in 0 until size) {
        val window = 0.5 - 0.5 * cos(2 * PI * index / size)
        val angle = 2 * PI * hertz * (start + index) / SAMPLE_RATE
        real += window * samples[start + index] * cos(angle)
        imaginary -= window * samples[start + index] * sin(angle)
    }
    return atan2(imaginary, real)
}

private const val SAMPLE_RATE = 48_000
private const val DRIFT_SECONDS = 0.02

/** The most a note may stray, leaving room for a piano's paired strings to beat against one another. */
private const val MAX_CENTS = 10
