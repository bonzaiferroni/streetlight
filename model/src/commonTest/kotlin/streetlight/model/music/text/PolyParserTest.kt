package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.Chroma
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.Mode
import streetlight.model.music.NotationId
import streetlight.model.music.Passage
import streetlight.model.music.PolyNote
import streetlight.model.music.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals

class PolyParserTest {

    @Test
    fun `a melody over a moving bass is kept, with notes of one start and length written as a chord`() {
        val text = "| [CEG]2 A/ G/ E & C, G, C, G, | [B,DF]2 [CE]2 & G,, G, C,2 |"
        val read = PolyParser(C_MAJOR).readNotation(NotationId.random(), null, text, FOUR_FOUR)

        assertEquals(emptyList(), read.errors)
        assertEquals(18, read.value.notes.size)
        assertKept(read.value, "| [CEG]2 A/ G/ [G,E] & C, G, C, | [B,DF]2 [C,CE]2 & G,, G, |")
    }

    @Test
    fun `a note held across a bar stays one note`() = assertKept(
        passageOf(8, noteOf(60, 3, 2)),
        "| z3 C- | C z3 |",
    )

    @Test
    fun `a note held across a bar is told apart from one struck with it`() = assertKept(
        passageOf(8, noteOf(60, 3, 2), noteOf(64, 4, 1)),
        "| z3 C- | [CE] z3 |",
    )

    @Test
    fun `a note repeated across a bar stays two notes`() = assertKept(
        passageOf(8, noteOf(60, 3, 1), noteOf(60, 4, 1)),
        "| z3 C | C z3 |",
    )

    @Test
    fun `a pickup stays before the downbeat`() = assertKept(
        passageOf(4, noteOf(67, -1, 1), noteOf(72, 0, 4)).copy(downbeat = Beats.of(1), measuresPerLine = 1),
        "G | c4 |",
    )

    @Test
    fun `every pitch is kept in every key`() {
        for (tonic in 0 until 12) for (mode in Mode.entries) {
            val key = Key(Chroma.of(tonic), mode)
            val notes = (21..108).mapIndexed { index, midi -> noteOf(midi, index, 1, key) }
            assertKept(passageOf(notes.size, *notes.toTypedArray()), key = key)
        }
    }

    @Test
    fun `a note sounding over another of its pitch is reported and skipped`() {
        val read = PolyParser(C_MAJOR).readNotation(NotationId.random(), null, "| C4 & z C z2 |", FOUR_FOUR)

        assertEquals(listOf(noteOf(60, 0, 4)), read.value.notes)
        assertEquals(1, read.errors.size, "the second note should be reported")
    }

    /** Asserts that [passage] reads back as it was from the text it writes in [key], which is [text] when given. */
    private fun assertKept(passage: Passage, text: String? = null, key: Key = C_MAJOR) {
        val parser = PolyParser(key)
        val written = parser.writeNotation(passage, FOUR_FOUR)
        val read = parser.readNotation(passage.notationId, passage.name, written, FOUR_FOUR)

        if (text != null) assertEquals(text, written)
        assertEquals(emptyList(), read.errors, "${key.label} should read without problems")
        assertEquals(passage, read.value.copy(measuresPerLine = passage.measuresPerLine), "in ${key.label}")
    }

    private fun passageOf(beats: Int, vararg notes: PolyNote) =
        Passage(NotationId.random(), null, notes.toList(), Beats.of(beats))

    private fun noteOf(midi: Int, start: Int, beats: Int, key: Key = C_MAJOR) =
        PolyNote(Beats.of(start), Interval.ofMidi(midi, key), Beats.of(beats))
}

private val C_MAJOR = Key(Chroma.of(0), Mode.Major)
private val FOUR_FOUR = TimeSignature(4, 4)
