package koala.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** What a user's markdown is read as, at the edges where a parser goes wrong. */
class MarkdownParserTest {

    private fun blocksOf(text: String) = MarkdownParser().parseBlocks(text).map { it.markdown }
    private fun spansOf(text: String) = MarkdownSpanParser().parse(text)
    private fun linkOf(text: String) = spansOf(text).filterIsInstance<MarkdownLink>().single()

    /** [spans] as text, each marked by its kind. */
    private fun shapeOf(text: String) = spansOf(text).joinToString("|") { span ->
        val kind = when (span) {
            is MarkdownText -> "text"
            is MarkdownEmphasis -> "em"
            is MarkdownStrong -> "strong"
            is MarkdownInlineCode -> "code"
            is MarkdownStrikethrough -> "strike"
            is MarkdownInlineImage -> "image"
            is MarkdownLink -> "link"
        }
        "$kind:${span.text}"
    }

    @Test
    fun an_address_keeps_its_parentheses() {
        assertEquals("https://en.wikipedia.org/wiki/Mercury_(planet)", linkOf("see [Mercury](https://en.wikipedia.org/wiki/Mercury_(planet)) tonight").url.value)
        assertEquals("text:(|link:a|text:)", shapeOf("([a](/b))"))
        val image = assertIs<MarkdownBlockImage>(blocksOf("![A star](/img/star_(1).jpg)").single())
        assertEquals("/img/star_(1).jpg", image.url.value)
    }

    @Test
    fun an_unclosed_parenthesis_stays_as_written() {
        assertEquals("text:[a](/b", shapeOf("[a](/b"))
        assertEquals("text:[a](/b_(c)", shapeOf("[a](/b_(c)"))
        assertEquals("text:![a](/b", shapeOf("![a](/b"))
    }

    @Test
    fun an_address_keeps_its_query() {
        assertEquals("https://example.com?a=1&b=2", linkOf("[a](https://example.com?a=1&b=2)").url.value)
        assertEquals("/events?city=denver#today", linkOf("[a](/events?city=denver#today)").url.value)
    }

    @Test
    fun an_image_alone_on_its_line_is_a_block() {
        assertIs<MarkdownBlockImage>(blocksOf("![a](/a.jpg)").single())
        assertIs<MarkdownBlockImage>(blocksOf("![a](/a.jpg)  ").single())
    }

    @Test
    fun images_that_share_a_line_are_inline() {
        val two = assertIs<MarkdownParagraph>(blocksOf("![a](/a.jpg) ![b](/b.jpg)").single())
        assertEquals(listOf("/a.jpg", "/b.jpg"), two.spans.filterIsInstance<MarkdownInlineImage>().map { it.url.value })
        val withText = assertIs<MarkdownParagraph>(blocksOf("![a](/a.jpg) at the door").single())
        assertEquals(" at the door", withText.spans.last().text)
    }

    @Test
    fun an_image_reads_its_arguments() {
        val image = assertIs<MarkdownBlockImage>(blocksOf("![a](/a.svg icon width=12)").single())
        assertEquals(ImageType.Svg to 12, image.type to image.width)
        assertEquals("/a.svg", image.url.value)
        assertEquals(ImageType.Image, assertIs<MarkdownBlockImage>(blocksOf("![a](/a.svg)").single()).type)
    }

    @Test
    fun a_lone_asterisk_is_an_asterisk() {
        assertEquals("text:2 * 3 * 4", shapeOf("2 * 3 * 4"))
        assertEquals("text:5* hotel", shapeOf("5* hotel"))
        assertEquals("text:a |em:b * c|text: d", shapeOf("a *b * c* d"))
    }

    @Test
    fun markers_with_nothing_between_them_stay_as_written() {
        assertEquals("text:f**** that", shapeOf("f**** that"))
        assertEquals("text:a ~~~~ b", shapeOf("a ~~~~ b"))
    }

    @Test
    fun code_keeps_the_markers_inside_it() {
        assertEquals("code:a*b*c", shapeOf("`a*b*c`"))
        assertEquals("code:[a](/b)", shapeOf("`[a](/b)`"))
        val fence = assertIs<MarkdownCodeBlock>(blocksOf("```kotlin\n# not a heading\n\n- nor a list\n```").single())
        assertEquals("kotlin" to "# not a heading\n\n- nor a list", fence.language to fence.code)
    }

    @Test
    fun an_unclosed_fence_runs_to_the_end() {
        assertEquals("a\n\nb", assertIs<MarkdownCodeBlock>(blocksOf("```\na\n\nb").single()).code)
    }

    @Test
    fun a_span_knows_its_place_in_the_source() {
        val text = "Meet at the **Mercury** on [Colfax](/l/mercury), *late*"
        spansOf(text).forEach { assertEquals(it.text, text.substring(it.index, it.index + it.text.length)) }
        val link = linkOf(text)
        assertEquals("/l/mercury", text.substring(link.urlIndex, link.urlIndex + link.url.value.length))
    }

    @Test
    fun a_hash_without_a_space_is_a_tag() {
        assertEquals("#denver", assertIs<MarkdownParagraph>(blocksOf("#denver").single()).spans.single().text)
        assertEquals(2, assertIs<MarkdownHeading>(blocksOf("## Tonight").single()).level)
    }

    @Test
    fun an_indented_item_is_a_sublist() {
        val list = assertIs<MarkdownOrderedList>(blocksOf("3. first\n4. second\n    1. inner\n5. third").single())
        assertEquals(3, list.startNumber)
        assertEquals(listOf(0, 1, 0), list.items.map { it.sublist?.items?.size ?: 0 })
    }

    @Test
    fun a_table_aligns_its_columns() {
        val table = assertIs<MarkdownTable>(blocksOf("| a | b |\n|:---|---:|\n| 1 | **2** |").single())
        assertEquals(listOf(MarkdownTableAlignment.Left, MarkdownTableAlignment.Right), table.alignments)
        assertIs<MarkdownStrong>(table.rows.single().cells[1].spans.single())
    }

    @Test
    fun a_quote_keeps_its_citation() {
        val quote = assertIs<MarkdownBlockquote>(blocksOf("> Be a giant.\n> -- A friend").single())
        assertEquals("A friend", quote.citation)
        assertEquals("Be a giant.", quote.paragraphs.single().spans.single().text)
    }

    @Test
    fun a_long_line_is_read_whole() {
        val long = "a".repeat(20_000)
        assertEquals("/$long.jpg", assertIs<MarkdownBlockImage>(blocksOf("![a](/$long.jpg)").single()).url.value)
        assertTrue(blocksOf("![a]($long").isNotEmpty())
    }

    @Test
    fun any_text_is_kept_or_marked_and_never_throws() {
        val pieces = listOf("*", "**", "~~", "`", "```", "[", "](", ")", "(", "![", "|", "> ", "- ", "1. ", "# ", "---", "\n", " ", "a", "b.c", "_ ", "--")
        val random = kotlin.random.Random(7)
        repeat(20_000) {
            val text = List(random.nextInt(1, 12)) { pieces.random(random) }.joinToString("")
            val parsed = runCatching { MarkdownParser().parseBlocks(text, keepBlanks = true) }
            assertTrue(parsed.isSuccess, "threw on ${text.replace("\n", "\\n")}: ${parsed.exceptionOrNull()}")
        }
    }
}
