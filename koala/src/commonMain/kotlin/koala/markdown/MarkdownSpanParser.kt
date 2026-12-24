package koala.markdown

import kampfire.model.toUrl

/** Parses the inline spans of a block. Unmatched markers are kept as plain text. */
class MarkdownSpanParser {

    private val spans = mutableListOf<MarkdownSpan>()

    private var text = ""
    private var to = 0
    private var cursor = 0
    private var plainStart = 0

    /** The spans of [text] between [from] and [to]. */
    fun parse(text: String, from: Int = 0, to: Int = text.length): List<MarkdownSpan> {
        spans.clear()
        this.text = text
        this.to = to
        cursor = from
        plainStart = from

        while (cursor < to) {
            val matched = parseStrong()
                    || parseEmphasis()
                    || parseStrikethrough()
                    || parseInlineCode()
                    || parseInlineImage()
                    || parseLink()
            if (!matched) cursor++
        }
        flushText()

        return spans.toList()
    }

    private fun flushText() {
        if (plainStart >= cursor) return
        spans.add(
            MarkdownText(
                text = text.substring(plainStart, cursor),
                index = plainStart,
            )
        )
    }

    private fun emit(span: MarkdownSpan, nextCursor: Int) {
        flushText()
        spans.add(span)
        cursor = nextCursor
        plainStart = nextCursor
    }

    private fun find(needle: String, from: Int): Int {
        val found = text.indexOf(needle, from)
        return when {
            found == -1 || found + needle.length > to -> -1
            else -> found
        }
    }

    /** The `)` that closes an address begun at [from], past any pairs opened inside it, or -1. */
    private fun findCloseParen(from: Int): Int {
        var depth = 0
        for (index in from until to) {
            when (text[index]) {
                '(' -> depth++
                ')' -> if (depth == 0) return index else depth--
            }
        }
        return -1
    }

    private fun parseStrong(): Boolean {
        if (cursor + 1 >= to || !text.startsWith("**", cursor)) return false
        val end = find("**", cursor + 2)
        if (end == -1) return false
        emit(
            MarkdownStrong(
                text = text.substring(cursor + 2, end),
                index = cursor + 2,
            ),
            end + 2,
        )
        return true
    }

    private fun parseEmphasis(): Boolean {
        // as CommonMark has it: a `*` opens only before a letter, and closes only after one, so 2 * 3 * 4 stays as written
        if (text[cursor] != '*' || cursor + 1 >= to || text[cursor + 1].isWhitespace()) return false
        var end = find("*", cursor + 1)
        while (end != -1 && text[end - 1].isWhitespace()) end = find("*", end + 1)
        if (end == -1 || end == cursor + 1) return false
        emit(
            MarkdownEmphasis(
                text = text.substring(cursor + 1, end),
                index = cursor + 1,
            ),
            end + 1,
        )
        return true
    }

    private fun parseStrikethrough(): Boolean {
        if (cursor + 1 >= to || !text.startsWith("~~", cursor)) return false
        val end = find("~~", cursor + 2)
        if (end == -1) return false
        emit(
            MarkdownStrikethrough(
                text = text.substring(cursor + 2, end),
                index = cursor + 2,
            ),
            end + 2,
        )
        return true
    }

    private fun parseInlineCode(): Boolean {
        if (text[cursor] != '`') return false
        val end = find("`", cursor + 1)
        if (end == -1) return false
        emit(
            MarkdownInlineCode(
                text = text.substring(cursor + 1, end),
                index = cursor + 1,
            ),
            end + 1,
        )
        return true
    }

    private fun parseInlineImage(): Boolean {
        if (cursor + 1 >= to || !text.startsWith("![", cursor)) return false
        val closeBracket = find("]", cursor + 2)
        if (closeBracket == -1) return false
        if (closeBracket + 1 >= to || text[closeBracket + 1] != '(') return false
        val closeParen = findCloseParen(closeBracket + 2)
        if (closeParen == -1) return false

        var urlStart = closeBracket + 2
        while (urlStart < closeParen && text[urlStart] == ' ') urlStart++

        val args = parseImageArgs(text.substring(closeBracket + 2, closeParen))
        emit(
            MarkdownInlineImage(
                altText = text.substring(cursor + 2, closeBracket),
                altTextIndex = cursor + 2,
                url = args.url.toUrl(),
                urlIndex = urlStart,
                width = args.width,
                type = args.type,
            ),
            closeParen + 1,
        )
        return true
    }

    private fun parseLink(): Boolean {
        if (text[cursor] != '[') return false
        val closeBracket = find("]", cursor + 1)
        if (closeBracket == -1) return false
        if (closeBracket + 1 >= to || text[closeBracket + 1] != '(') return false
        val closeParen = findCloseParen(closeBracket + 2)
        if (closeParen == -1) return false

        emit(
            MarkdownLink(
                text = text.substring(cursor + 1, closeBracket),
                index = cursor + 1,
                url = text.substring(closeBracket + 2, closeParen).toUrl(),
                urlIndex = closeBracket + 2,
            ),
            closeParen + 1,
        )
        return true
    }
}

/** The URL, type and width of an image, read from its markdown arguments. */
data class ParsedImageArgs(
    val url: String,
    val type: ImageType,
    val width: Int? = null,
)

internal fun parseImageArgs(raw: String): ParsedImageArgs {
    val trimmed = raw.trim()
    if (' ' !in trimmed) return ParsedImageArgs(url = trimmed, type = imageTypeOf(trimmed).withoutIcon())
    val args = trimmed.split(' ')
    val url = args.first()
    val type = imageTypeOf(url)
    return ParsedImageArgs(
        url = url,
        type = if (args.argValue("icon") != null) type else type.withoutIcon(),
        width = args.argValue("width")?.toIntOrNull(),
    )
}

/** The value of [key] in these args, "" for a bare key, or null if absent. */
internal fun List<String>.argValue(key: String): String? = firstNotNullOfOrNull { arg ->
    when {
        arg == key -> ""
        arg.startsWith(key) && arg.getOrNull(key.length) == '=' -> arg.substring(key.length + 1)
        else -> null
    }
}

/** An svg renders as a plain image unless the `icon` arg asks for the mask. */
private fun ImageType.withoutIcon() = if (this == ImageType.Svg) ImageType.Image else this

private fun imageTypeOf(url: String): ImageType {
    val extension = url.substringAfterLast('.', "").lowercase()
    return ImageType.entries.firstOrNull { extension in it.extensions } ?: ImageType.Image
}

/** The kind of image a URL points to, by its extension. A `.json` file is a Lottie animation. */
enum class ImageType(vararg extensions: String) {
    Image,
    Lottie("json"),
    Svg("svg");
    // Video("mp4", "webm");

    val extensions = extensions.toSet()
}