package streetlight.web.integration

import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Mode
import streetlight.model.music.TimeSignature
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.beatFeaturesOf
import streetlight.model.music.analysis.beatGridOf
import streetlight.model.music.analysis.clipSectionsOf
import streetlight.model.music.analysis.keyGuessesOf
import streetlight.model.music.analysis.noteActivationsOf
import streetlight.model.music.analysis.onsetCurveOf
import streetlight.model.music.analysis.recognizedChromaOf
import streetlight.model.music.analysis.tempoGuessesOf
import streetlight.model.music.analysis.timbreOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListenAnalysisTest {

    @Test
    fun `a progression in G major is guessed as G major`() {
        val samples = waveOf(chordsOf(G_MAJOR_PROGRESSION, bars = 4), bpm = 100.0)

        val best = keyGuessesFor(samples).first()

        assertEquals(Key(Chroma.of(7), Mode.Major), best.key)
    }

    @Test
    fun `a progression in A minor ranks A minor above C major`() {
        val samples = waveOf(chordsOf(A_MINOR_PROGRESSION, bars = 4), bpm = 100.0)

        val guesses = keyGuessesFor(samples)
        val aMinor = guesses.indexOfFirst { it.key == Key(Chroma.of(9), Mode.Minor) }
        val cMajor = guesses.indexOfFirst { it.key == Key(Chroma.of(0), Mode.Major) }

        assertTrue(aMinor < cMajor, "A minor should rank above C major, ranked $aMinor and $cMajor")
    }

    @Test
    fun `chords struck at 100 bpm are guessed as 100 bpm in 4-4`() {
        val samples = waveOf(chordsOf(ALTERNATING_PROGRESSION, bars = 8), bpm = 100.0)

        val guesses = tempoGuessesOf(onsetCurveOf(samples, SAMPLE_RATE))
        val best = guesses.first()
        val certaintyNear = { bpm: Double -> guesses.filter { abs(it.bpm - bpm) < 2 }.sumOf { it.certainty } }

        assertEquals(100, best.bpm.roundToInt())
        assertEquals(TimeSignature(4, 4), best.time)
        assertTrue(best.certainty > certaintyNear(50.0), "100 bpm should outrank half its tempo")
        assertTrue(best.certainty > certaintyNear(200.0), "100 bpm should outrank double its tempo")
    }

    @Test
    fun `chords changing every three beats are guessed in 3-4`() {
        val samples = waveOf(chordsOf(ALTERNATING_PROGRESSION, bars = 8, beatsPerBar = 3), bpm = 100.0)

        val best = tempoGuessesOf(onsetCurveOf(samples, SAMPLE_RATE)).first()

        assertEquals(100, best.bpm.roundToInt())
        assertEquals(TimeSignature(3, 4), best.time)
    }

    @Test
    fun `chords struck at 100 bpm are tracked on each beat with downbeats on the bar lines`() {
        val samples = waveOf(chordsOf(ALTERNATING_PROGRESSION, bars = 8), bpm = 100.0)
        val curve = onsetCurveOf(samples, SAMPLE_RATE)

        val grid = beatGridOf(curve, noteActivationsOf(samples, SAMPLE_RATE), tempoGuessesOf(curve).first())
        val steps = grid.beatSeconds.zipWithNext { before, after -> after - before }
        val downbeats = grid.beatSeconds.filterIndexed { index, _ -> grid.isDownbeat(index) }
        val barSeconds = 4 * 60 / 100.0

        assertTrue(steps.all { abs(it - 0.6) < 0.02 }, "each beat should follow 0.6 s after the last: $steps")
        assertTrue(downbeats.isNotEmpty(), "some beats should fall on downbeats")
        assertTrue(
            downbeats.all { abs(it - (it / barSeconds).roundToInt() * barSeconds) < 0.05 },
            "each downbeat should fall on a bar line: $downbeats",
        )
    }

    @Test
    fun `a passage that returns after another is heard in its first group again, on the bar lines`() {
        val progression = List(12) { ALTERNATING_PROGRESSION } + List(12) { MINOR_PROGRESSION } + List(12) { ALTERNATING_PROGRESSION }
        val beats = progression.flatMapIndexed { bar, chords -> List(4) { chords[bar % chords.size] } }
        val samples = waveOf(beats, bpm = 100.0)
        val curve = onsetCurveOf(samples, SAMPLE_RATE)
        val notes = noteActivationsOf(samples, SAMPLE_RATE)
        val grid = beatGridOf(curve, notes, tempoGuessesOf(curve).first())

        val sections = clipSectionsOf(grid, beatFeaturesOf(grid, notes, timbreOf(samples, SAMPLE_RATE)))
        val barSeconds = 4 * 60 / 100.0

        assertEquals(listOf(0, 1, 0), sections.map { it.group })
        sections.drop(1).zip(listOf(12, 24)) { section, bar ->
            assertTrue(abs(grid.beatSeconds[section.startBeat] - bar * barSeconds) < 0.1, "a section should start at bar $bar")
        }
    }

    @Test
    fun `silence gives every key the same certainty`() {
        val certainties = keyGuessesFor(FloatArray(SAMPLE_RATE * 4)).map { it.certainty }

        assertTrue(certainties.all { abs(it - 1.0 / 24) < 1e-9 }, "each of 24 keys should hold 1/24")
    }
}

/** A chord struck on each beat: the midi notes of [progression], one chord a bar of [beatsPerBar], played [bars] bars. */
private fun chordsOf(progression: List<List<Int>>, bars: Int, beatsPerBar: Int = 4) =
    (0 until bars).flatMap { bar -> List(beatsPerBar) { progression[bar % progression.size] } }

/** The key guesses for [samples], read through the chords recognized in their note activations. */
private fun keyGuessesFor(samples: FloatArray): List<KeyGuess> {
    val notes = noteActivationsOf(samples, SAMPLE_RATE)
    return keyGuessesOf(recognizedChromaOf(notes))
}

/**
 * The samples of [beats] struck at [bpm], each a chord of midi notes with a few harmonics, rising in 5 ms and decaying
 * through the beat, as a plucked string does.
 */
private fun waveOf(beats: List<List<Int>>, bpm: Double): FloatArray {
    val beatSamples = (SAMPLE_RATE * 60 / bpm).toInt()
    val samples = FloatArray(beatSamples * beats.size)
    beats.forEachIndexed { beat, midis ->
        val start = beat * beatSamples
        for (offset in 0 until beatSamples) {
            val seconds = offset.toDouble() / SAMPLE_RATE
            val envelope = minOf(1.0, seconds / ATTACK_SECONDS) * exp(-seconds / DECAY_SECONDS)
            var value = 0.0
            for (midi in midis) {
                val hertz = 440 * 2.0.pow((midi - 69) / 12.0)
                for (harmonic in 1..HARMONICS) value += sin(2 * PI * hertz * harmonic * seconds) / harmonic
            }
            samples[start + offset] = (value * envelope * GAIN / midis.size).toFloat()
        }
    }
    return samples
}

// G, C, D, G
private val G_MAJOR_PROGRESSION = listOf(listOf(55, 59, 62), listOf(60, 64, 67), listOf(62, 66, 69), listOf(55, 59, 62))

// G, C: a chord that returns every two bars and never sooner, so only the bar repeats in time with the meter
private val ALTERNATING_PROGRESSION = listOf(listOf(55, 59, 62), listOf(60, 64, 67))

// Am, F: a second passage, alternating as the first does but on other chords
private val MINOR_PROGRESSION = listOf(listOf(57, 60, 64), listOf(53, 57, 60))

// Am, Dm, E, Am
private val A_MINOR_PROGRESSION = listOf(listOf(57, 60, 64), listOf(62, 65, 69), listOf(64, 68, 71), listOf(57, 60, 64))

private const val SAMPLE_RATE = 48000
private const val HARMONICS = 4
private const val ATTACK_SECONDS = 0.005
private const val DECAY_SECONDS = 0.25
private const val GAIN = 0.3
