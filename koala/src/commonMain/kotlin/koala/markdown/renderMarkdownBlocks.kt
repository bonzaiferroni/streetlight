package koala.markdown

import koala.SvgFile
import koala.component.button
import koala.interop.KoalaFun
import koala.interop.ThisElement
import koala.modifier.*
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.blockQuote
import kotlinx.html.cite
import kotlinx.html.code
import kotlinx.html.figcaption
import kotlinx.html.figure
import kotlinx.html.hr
import kotlinx.html.ol
import kotlinx.html.onClick
import kotlinx.html.pre
import kotlinx.html.style
import kotlinx.html.table
import kotlinx.html.tbody
import kotlinx.html.td
import kotlinx.html.th
import kotlinx.html.thead
import kotlinx.html.tr
import kotlinx.html.ul
import koala.component.filigree
import koala.component.heading
import koala.component.heading1
import koala.component.heading2
import koala.component.heading3
import koala.component.heading4
import koala.component.heading5
import koala.component.heading6
import koala.component.image
import koala.component.span
import koala.component.textBlock
import koala.component.ListStyleDisc
import koala.component.ListStyleMinus
import koala.component.ListStylePlus
import koala.component.div
import koala.component.listItem
import koala.component.row
import koala.page.TagConfig

/** Renders [blocks] as HTML. */
fun FlowContent.renderMarkdownBlocks(blocks: List<ParsedBlock>) {
    div {
        addModifiers(MarkdownStyle.Block)
        blocks.forEach { block ->
            when (val markdown = block.markdown) {
                is MarkdownHeading -> renderHeading(markdown)
                is MarkdownParagraph -> renderParagraph(markdown)
                is MarkdownBlockquote -> renderBlockquote(markdown)
                is MarkdownCodeBlock -> renderCodeBlock(markdown)
                MarkdownHorizontalRule -> renderHorizontalRule()
                is MarkdownBlockImage -> renderImage(markdown)
                is MarkdownOrderedList -> renderOrderedList(markdown)
                is MarkdownUnorderedList -> renderUnorderedList(markdown)
                is MarkdownTable -> renderTable(markdown)
            }
        }
    }
}

/** Renders [heading], centered, in a [filigree] when it asks for one. */
fun FlowContent.renderHeading(heading: MarkdownHeading) {
    val block: FlowContent.() -> Unit = {
        when (heading.level) {
            1 -> heading1 { renderMarkdownSpans(heading.spans) }
            2 -> heading2 { renderMarkdownSpans(heading.spans) }
            3 -> heading3 { renderMarkdownSpans(heading.spans) }
            4 -> heading4 { renderMarkdownSpans(heading.spans) }
            5 -> heading5 { renderMarkdownSpans(heading.spans) }
            6 -> heading6 { renderMarkdownSpans(heading.spans) }
            else -> error("invalid markdown")
        }
    }
    if (heading.filigree) filigree(MarkdownStyle.Heading, block = block) else div(MarkdownStyle.Heading, block)
}

/** Renders [block] as a paragraph, with its first inline image floated beside it. */
fun FlowContent.renderParagraph(block: MarkdownParagraph) {
    textBlock {
        addModifiers(MarkdownStyle.Paragraph)
        renderFirstInlineImage(block.spans)
        renderMarkdownSpans(block.spans)
    }
}

/** Renders [block] as a blockquote, with its citation below. */
fun FlowContent.renderBlockquote(block: MarkdownBlockquote) {
    figure {
        addModifiers(MarkdownStyle.Blockquote)
        blockQuote {
            block.paragraphs.forEach {
                renderParagraph(it)
            }
        }
        block.citation?.let {
            figcaption {
                +"— "
                cite { +it }
            }
        }
    }
}

/** Renders [block] as preformatted code, marked with its language for highlight.js to color in the browser. A button copies it. */
fun FlowContent.renderCodeBlock(block: MarkdownCodeBlock) {
    div(MarkdownStyle.CodeBlock) {
        pre {
            code {
                addModifiers(CodeLanguage.classOf(block.language))
                +block.code
            }
        }
        button(SvgFile.Copy.small, "Copy code", MarkdownStyle.CodeCopy) {
            type = ButtonType.button
            onClick = KoalaFun.copyCode.invokeJs(ThisElement)
        }
    }
}

fun FlowContent.renderHorizontalRule() {
    hr { }
}

/** Renders [block] as a figure captioned with its alt text. */
fun FlowContent.renderImage(block: MarkdownBlockImage) {
    figure {
        addModifiers(MarkdownStyle.BlockImage)
        block.width?.let { addModifiers(MaxWidth(it)) }

        when (block.type) {
            ImageType.Image -> renderBasicImage(block)
            ImageType.Lottie -> renderLottieImage(block)
            ImageType.Svg -> renderSvgImage(block)
        }
        figcaption {
            +block.altText
        }
    }
}

/** Renders [block], ordered or unordered. */
fun FlowContent.renderList(block: MarkdownList) {
    when (block) {
        is MarkdownOrderedList -> renderOrderedList(block)
        is MarkdownUnorderedList -> renderUnorderedList(block)
    }
}

/** Renders [block] as an ordered list, with nested lists. */
fun FlowContent.renderOrderedList(block: MarkdownOrderedList) {
    ol {
        addModifiers(MarkdownStyle.OrderedList)
        start = block.startNumber.toString()

        block.items.forEach { item ->
            listItem {
                span {
                    renderFirstInlineImage(item.spans)
                    renderMarkdownSpans(item.spans)
                }
                item.sublist?.let {
                    renderList(it)
                }
            }
        }
    }
}

/** Renders [block] as an unordered list, with the bullet its marker chooses and nested lists. */
fun FlowContent.renderUnorderedList(block: MarkdownUnorderedList) {
    val markerMod = when (block.marker) {
        '*' -> ListStyleDisc
        '-' -> ListStyleMinus
        '+' -> ListStylePlus
        else -> null
    }

    val paddingMod = when (block.marker) {
        '_' -> null
        else -> PaddingLeft(3)
    }

    ul {
        addModifiers(MarkdownStyle.UnorderedList, paddingMod, markerMod)
        block.items.forEach { item ->
            listItem {
                span {
                    renderFirstInlineImage(item.spans)
                    renderMarkdownSpans(item.spans)
                }
                item.sublist?.let {
                    renderList(it)
                }
            }
        }
    }
}

/** Renders [block] as a table. A cell holding only an image shows the image. */
fun FlowContent.renderTable(block: MarkdownTable) {
    val hasHeader = block.header.cells.any { it.spans.isNotEmpty() }

    table {
        addModifiers(AlignSelfStart)
        if (hasHeader) {
            thead {
                tr {
                    block.header.cells.forEachIndexed { index, cell ->
                        th {
                            applyAlignment(block.alignments.getOrNull(index))
                            renderMarkdownSpans(cell.spans)
                        }
                    }
                }
            }
        }
        tbody {
            block.rows.forEach { row ->
                tr {
                    row.cells.forEachIndexed { index, cell ->
                        td {
                            applyAlignment(block.alignments.getOrNull(index))
                            val image = cell.spans.singleOrNull() as? MarkdownInlineImage
                            if (image != null) {
                                renderBasicImage(image)
                            } else {
                                renderMarkdownSpans(cell.spans)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun TagConfig.applyAlignment(
    alignment: MarkdownTableAlignment?
) {
    when (alignment) {
        MarkdownTableAlignment.Center -> addModifiers(TextAlignCenter)
        MarkdownTableAlignment.Right -> addModifiers(TextAlignRight)
        else -> Unit
    }
}