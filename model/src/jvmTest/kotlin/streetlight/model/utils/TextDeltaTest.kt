package streetlight.model.utils

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class TextDeltaTest {

    @Test
    fun `a delta gives back both texts`() {
        listOf(
            "The fox sleeps." to "The red fox sleeps now.",
            "two  spaces" to "two spaces",
            prose(1, 400) to prose(2, 380),
            "" to "added",
            "removed" to "",
        ).forEach { (old, new) ->
            val delta = createTextDelta(old, new)
            assertEquals(old, delta.segments.filter { it !is AddedText }.joinToString("") { it.text }, "the old text should be given back")
            assertEquals(new, delta.segments.filter { it !is RemovedText }.joinToString("") { it.text }, "the new text should be given back")
        }
    }

    @Test
    fun `a word added to a sentence shows as that word`() {
        val delta = createTextDelta("The fox sleeps.", "The red fox sleeps.")

        assertEquals(listOf(CommonText("The "), AddedText("red "), CommonText("fox sleeps.")), delta.segments)
        assertEquals(4, delta.addedLength, "the added length should count the added characters")
        assertEquals(0, delta.removedLength)
    }

    @Test
    fun `a rewrite of two long texts is quick`() {
        val time = measureTime { createTextDelta(prose(3, 8000), prose(4, 8000)) }

        assertTrue(time < 5.seconds, "an 8000-character rewrite took $time")
    }

    private fun prose(seed: Int, length: Int) = buildString {
        val random = Random(seed)
        while (this.length < length) append(WORDS[random.nextInt(WORDS.size)]).append(if (random.nextInt(9) == 0) ".  " else " ")
    }
}

private val WORDS = "the quick brown fox jumps over a lazy dog under the starry sky near an old lamp".split(" ")
