package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.ChordNote
import streetlight.model.music.ChordQuality
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Meter
import streetlight.model.music.Mode
import streetlight.model.music.NotationId
import streetlight.model.music.Progression
import streetlight.model.music.Seventh
import kotlin.test.Test
import kotlin.test.assertEquals

class ChordParserTest {

    @Test
    fun `a chord of any length is kept from any place in a measure`() {
        for (meter in METERS) for (start in 0 until sixteenthsOf(meter)) for (length in 1..sixteenthsOf(meter) + 5) {
            // the last chord fills its measure, as a measure's chords share it
            val left = (sixteenthsOf(meter) * 3 - start - length)
            assertKept(progressionOf(restOf(start), noteOf(chordOf(0), length), noteOf(chordOf(7), left)), meter)
        }
    }

    @Test
    fun `every quality and seventh is kept on every root in every key`() {
        for (tonic in 0 until 12) for (quality in ChordQuality.entries) for (seventh in listOf(null) + Seventh.entries) {
            // a diminished chord writes its seventh as it writes a minor one, and no other chord takes a diminished one
            if ((quality == ChordQuality.Diminished) != (seventh == Seventh.Diminished) && (seventh == Seventh.Diminished || seventh == Seventh.Minor)) continue
            val chords = (0 until 12).map { noteOf(chordOf(it, quality, seventh), 16) }
            assertKept(progressionOf(*chords.toTypedArray()), FOUR_FOUR, Key(Chroma.of(tonic), Mode.Major))
        }
    }

    @Test
    fun `a pickup of whole pulses stays before the downbeat`() =
        assertKept(progressionOf(noteOf(chordOf(7), 8), noteOf(chordOf(0), 16)).copy(downbeat = sixteenths(8)), FOUR_FOUR)

    private fun assertKept(progression: Progression, meter: Meter, key: Key = C_MAJOR) {
        val parser = ChordParser(key)
        val written = parser.writeNotation(progression, meter)
        val read = parser.readNotation(progression.notationId, progression.name, written, meter)

        assertEquals(emptyList(), read.errors, "$written should read without problems")
        assertEquals(progression.notes, read.value.notes, "$written in $meter")
        assertEquals(progression.downbeat, read.value.downbeat, written)
    }

    private fun progressionOf(vararg notes: ChordNote) = Progression(NotationId.random(), null, notes.filter { it.beats.ticks > 0 })
    private fun noteOf(chord: Chord, length: Int) = ChordNote(chord, sixteenths(length))
    private fun restOf(length: Int) = ChordNote(null, sixteenths(length))
    private fun chordOf(root: Int, quality: ChordQuality = ChordQuality.Major, seventh: Seventh? = null) =
        Chord(Chroma.of(root), quality, seventh, null, emptySet(), emptySet(), null)
}

private fun sixteenths(count: Int) = Beats.of(count, 4)
private fun sixteenthsOf(meter: Meter) = meter.measure.ticks / sixteenths(1).ticks

private val C_MAJOR = Key(Chroma.of(0), Mode.Major)
private val FOUR_FOUR = Meter(4, 4)
private val METERS = listOf(FOUR_FOUR, Meter(3, 4), Meter(6, 8), Meter(7, 8))
