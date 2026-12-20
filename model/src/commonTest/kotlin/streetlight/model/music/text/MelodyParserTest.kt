package streetlight.model.music.text

import streetlight.model.music.Articulation
import streetlight.model.music.Beats
import streetlight.model.music.Chroma
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MelodyNote
import streetlight.model.music.Meter
import streetlight.model.music.Mode
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import kotlin.test.Test
import kotlin.test.assertEquals

class MelodyParserTest {

    @Test
    fun `a note held across a bar line reads as one note`() {
        val read = MelodyParser(C_MAJOR).readNotation(NotationId.random(), null, "| 0 0 0 1 | - 2 0 0 |", FOUR_FOUR)

        assertEquals(emptyList(), read.errors)
        assertEquals(listOf(null to 3, 60 to 2, 62 to 1, null to 2), read.value.notes.joinRests().map { (midi, ticks) -> midi to ticks / Beats.of(1).ticks })
    }

    @Test
    fun `a note of any length is kept from any place in a measure`() {
        for (meter in METERS) for (start in 0 until sixteenthsOf(meter)) for (length in 1..sixteenthsOf(meter) + 5) {
            assertKept(phraseOf(restOf(start), noteOf(64, length), noteOf(65, 1)), meter)
        }
    }

    @Test
    fun `every pitch is kept in every key`() {
        for (tonic in 0 until 12) for (mode in Mode.entries) {
            assertKept(phraseOf(*(36..96).map { noteOf(it, 4, Key(Chroma.of(tonic), mode)) }.toTypedArray()), FOUR_FOUR, Key(Chroma.of(tonic), mode))
        }
    }

    @Test
    fun `a pickup stays before the downbeat`() =
        assertKept(phraseOf(noteOf(67, 6), noteOf(72, 16)).copy(downbeat = sixteenths(6)), FOUR_FOUR)

    @Test
    fun `a slur held across a bar line is kept`() = assertKept(
        phraseOf(restOf(12), noteOf(60, 2), noteOf(62, 6).slurred(), noteOf(64, 2).slurred(), noteOf(65, 10)),
        FOUR_FOUR,
    )

    private fun assertKept(phrase: Phrase, meter: Meter, key: Key = C_MAJOR) {
        val parser = MelodyParser(key)
        val written = parser.writeNotation(phrase, meter)
        val read = parser.readNotation(phrase.notationId, phrase.name, written, meter)

        assertEquals(emptyList(), read.errors, "$written should read without problems")
        // a long rest is written a beat at a time
        assertEquals(phrase.notes.joinRests(), read.value.notes.joinRests(), "$written in $meter")
        assertEquals(phrase.notes.map { it.articulation }.filterNotNull(), read.value.notes.map { it.articulation }.filterNotNull(), written)
        assertEquals(phrase.downbeat, read.value.downbeat, written)
    }

    /** Each note as its pitch in C and its ticks, with the rests beside each other joined. */
    private fun List<MelodyNote>.joinRests() = fold(emptyList<Pair<Int?, Int>>()) { joined, note ->
        val last = joined.lastOrNull()
        if (note.interval == null && last != null && last.first == null) joined.dropLast(1) + (null to last.second + note.beats.ticks)
        else joined + (note.interval?.toMidi(C_MAJOR) to note.beats.ticks)
    }

    private fun phraseOf(vararg notes: MelodyNote) = Phrase(NotationId.random(), null, notes.filter { it.beats.ticks > 0 })
    private fun noteOf(midi: Int, length: Int, key: Key = C_MAJOR) = MelodyNote(Interval.ofMidi(midi, key), sixteenths(length))
    private fun restOf(length: Int) = MelodyNote(null, sixteenths(length))
    private fun MelodyNote.slurred() = copy(articulation = Articulation.Legato)
}

private fun sixteenths(count: Int) = Beats.of(count, 4)
private fun sixteenthsOf(meter: Meter) = meter.measure.ticks / sixteenths(1).ticks

private val C_MAJOR = Key(Chroma.of(0), Mode.Major)
private val FOUR_FOUR = Meter(4, 4)
private val METERS = listOf(FOUR_FOUR, Meter(3, 4), Meter(6, 8), Meter(7, 8))
