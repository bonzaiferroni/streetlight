@file:Suppress("CssInvalidHtmlTagReference")

package koala.modifier

import kotlinx.css.FontWeight
import kotlinx.css.rem

val Prose = Class("prose")

object TypographyStyle {
    val Heading1Size = 4.rem
    val Heading1Weight = FontWeight.w200
    val Heading2Size = 2.5.rem
    val Heading2Weight = FontWeight.w200
    val Heading3Size = 2.rem
    val Heading3Weight = FontWeight.w300
    val Heading4Size = 1.6.rem
    val Heading4Weight = FontWeight.w300
    val Heading5Size = 1.3.rem
    val Heading5Weight = FontWeight.w400
    val Heading6Size = .9.rem
    val Heading6Weight = FontWeight.w400
    val ParagraphSize = 1.1.rem
    val ParagraphLeading = 1.4
    val SmallTextSize = .9.rem
    val LargeTextSize = 1.4.rem

    const val SansFamily = "\"Fira Sans\", system-ui, -apple-system, \"Segoe UI\", Roboto, sans-serif"
    const val MonoFamily = "ui-monospace, Menlo, Consolas, monospace"
}

// language="CSS"
val TypographyCss get() = with(TypographyStyle) { """

span,
p {

}

h1 {
    font-size: $Heading1Size;
    font-weight: $Heading1Weight;
}

h2 {
    font-size: $Heading2Size;
    font-weight: $Heading2Weight;
}

h2$Bold {
    font-weight: 300;
}

h3 {
    font-size: $Heading3Size;
    font-weight: $Heading3Weight;
}

h3$Bold {
    font-weight: 400;
}

h4 {
    font-size: $Heading4Size;
    font-weight: $Heading4Weight;
}

h4$Bold {
    font-weight: 400;
}

h5 {
    font-size: $Heading5Size;
    font-weight: $Heading5Weight;
}

h6 {
    font-size: $Heading6Size;
    font-weight: $Heading6Weight;
    text-transform: uppercase;
}

$Prose {
    line-height: 1.7;
    
    $FlexColumn {
        gap: var(--unit-2);
    }
}

@media (max-width: 600px) {
    h1$Shrinkable,
    $Shrinkable h1 { font-size: calc($Heading1Size * 0.8); }
    h2$Shrinkable,
    $Shrinkable h2 { font-size: calc($Heading2Size * 0.8); }
    h3$Shrinkable,
    $Shrinkable h3 { font-size: calc($Heading3Size * 0.8); }
}

p {
    text-overflow: ellipsis;
}
"""}

