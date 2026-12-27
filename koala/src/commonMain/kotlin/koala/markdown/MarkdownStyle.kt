package koala.markdown

import koala.SvgFile
import koala.modifier.Class
import koala.component.LottieClass
import koala.modifier.DisplayStyle
import koala.modifier.Units
import koala.modifier.KoalaVar

/** The classes of rendered markdown. */
object MarkdownStyle {
    val Container = Class("md")
    val Block = Container.withBemElement("block")
    val Heading = Container.withBemElement("heading")
    val Paragraph = Container.withBemElement("paragraph")
    val UnorderedList = Container.withBemElement("unordered-list")
    val OrderedList = Container.withBemElement("ordered-list")
    val InlineImage = Container.withBemElement("inline-image")
    val InlineImageCaption = Container.withBemElement("inline-image-caption")
    val BlockImage = Container.withBemElement("block-image")
    val Blockquote = Container.withBemElement("blockquote")
    val CodeBlock = Container.withBemElement("code-block")
    val CodeCopy = Container.withBemElement("code-copy")

    /** On [CodeCopy] for a moment after it copies. */
    val IsCopied = Class("is-copied")
}

/** The class that names the language of a code block, as highlight.js reads it. */
object CodeLanguage {
    const val Prefix = "language-"

    private val nameRegex = Regex("[a-z0-9+#-]+")

    /** The class of [language], or `null` without one. The name may be a visitor's, so only a plain word becomes a class. */
    fun classOf(language: String?) = language?.lowercase()?.takeIf { nameRegex.matches(it) }?.let { Class("$Prefix$it") }
}

val FloatLeft = Class("float-left")
val FloatRight = Class("float-right")

// language="CSS"
val MarkdownCss get() = with(MarkdownStyle) { """

$Container {
    code {
        font-size: 0.875em;
        padding: 0.1em 0.3em 0.05em;
        background-color: ${KoalaVar.VoidBg};
        border: 1px solid ${KoalaVar.OutlineMidFg};
        border-radius: calc(4px * ${KoalaVar.Curve});
        color: ${KoalaVar.SeaGreenFg};
    }

    /* a code block is one box, where code in a sentence is boxed by itself */
    pre {
        overflow-x: auto;
        padding: 1em;
        background-color: ${KoalaVar.VoidBg};
        border: 1px solid ${KoalaVar.OutlineMidFg};
        border-radius: calc(8px * ${KoalaVar.Curve});

        > code {
            padding: 0;
            background: none;
            border: none;
            color: ${KoalaVar.InkFg};
        }
    }
}

$CodeBlock { position: relative; }

$CodeCopy {
    position: absolute;
    top: .75em;
    right: .75em;

    &$IsCopied { mask-image: url("${SvgFile.Check.small}"); }
}

@media (hover: hover) {
    $CodeBlock:not(:hover) $CodeCopy:not(:focus-visible, $IsCopied) { opacity: .4; }
}

$FloatRight {
    float: right;
    clear: right;
}

$FloatLeft {
    float: left;
    clear: left;
}

$Block > * + * {
    margin-top: var(--unit-1);
}

/* after the block spacing, so a heading's wider margin wins */
$Heading {
    margin-top: ${Units(3)};
    text-align: center;
    opacity: ${DisplayStyle.HighOpacity};
}

$OrderedList {
    padding-inline-start: ${Units(3)};
}

$UnorderedList {
    list-style: none;
}

$InlineImage {
    max-width: 33%;
    height: auto;
    display: inline-block;
}

/* a lottie has no width of its own for the float to shrink to */
$InlineImage:has(> ${LottieClass.Core}) { width: 33%; }

$Paragraph {
    white-space: pre-line;
}

$BlockImage figcaption,
$InlineImageCaption {
    display: block;
    text-align: center;
    font-style: italic;
    font-size: 1rem;
    color: rgba(${KoalaVar.Ink}, .7);
}

$BlockImage {
    text-align: center;
    
    img {
        margin: auto;
    }
}

${EditorStyle.BlockType.selector(ContentBlock.BlockQuote)},
blockquote {
    margin-inline-start: 1rem;
    padding-inline-start: 1rem;
    border-inline-start: 2px solid ${KoalaVar.PrimaryFg};
}

$Blockquote {
    figcaption {
        text-align: right;
        opacity: ${DisplayStyle.HighOpacity};
    }
}

""" }