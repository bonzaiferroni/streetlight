package streetlight.web.view

import koala.modifier.*

object ComposerStyle {
    val Shelf = Class("composer-shelf")
}

//language="CSS"
val ComposerCss get() = with(ComposerStyle) { """

/* motifs keep the width they would take in the grid, wrapping to new lines */
$Shelf {
    display: flex;
    flex-wrap: wrap;
    gap: ${OverviewStyle.SECTION_GAP_PX}px;
}
""" }
