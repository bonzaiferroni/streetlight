package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.LyricNote
import streetlight.model.music.Meter
import streetlight.model.music.NotationId
import streetlight.model.music.Stanza
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricParserTest {

    @Test
    fun `a syllable of any length is kept from any place in a measure`() {
        for (meter in METERS) for (start in 0 until sixteenthsOf(meter)) for (length in 1..sixteenthsOf(meter) + 5) {
            assertKept(stanzaOf(restOf(start), syllableOf("won-", length), syllableOf("der", 1)), meter)
        }
    }

    @Test
    fun `punctuation stays with its word`() =
        assertKept(stanzaOf(syllableOf("Don't,", 4), syllableOf("\"stop\"", 3), syllableOf("me!", 9)), FOUR_FOUR)

    @Test
    fun `a pickup stays before the downbeat`() =
        assertKept(stanzaOf(syllableOf("A-", 4), syllableOf("ma-", 8), syllableOf("zing", 8)).copy(downbeat = sixteenths(4)), FOUR_FOUR)

    private fun assertKept(stanza: Stanza, meter: Meter) {
        val written = LyricParser.writeNotation(stanza, meter)
        val read = LyricParser.readNotation(stanza.notationId, stanza.name, written, meter)

        assertEquals(emptyList(), read.errors, "$written should read without problems")
        // a long rest is written a beat at a time
        assertEquals(stanza.notes.joinRests(), read.value.notes.joinRests(), "$written in $meter")
        assertEquals(stanza.downbeat, read.value.downbeat, written)
    }

    private fun List<LyricNote>.joinRests() = fold(emptyList<LyricNote>()) { joined, note ->
        val last = joined.lastOrNull()
        if (note.text == null && last != null && last.text == null) joined.dropLast(1) + last.copy(beats = last.beats + note.beats)
        else joined + note
    }

    private fun stanzaOf(vararg notes: LyricNote) = Stanza(NotationId.random(), null, notes.filter { it.beats.ticks > 0 })
    private fun syllableOf(text: String, length: Int) = LyricNote(text, sixteenths(length))
    private fun restOf(length: Int) = LyricNote(null, sixteenths(length))
}

private fun sixteenths(count: Int) = Beats.of(count, 4)
private fun sixteenthsOf(meter: Meter) = meter.measure.ticks / sixteenths(1).ticks

private val FOUR_FOUR = Meter(4, 4)
private val METERS = listOf(FOUR_FOUR, Meter(3, 4), Meter(6, 8), Meter(7, 8))
