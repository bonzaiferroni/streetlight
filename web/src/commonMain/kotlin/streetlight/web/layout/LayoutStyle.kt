package streetlight.web.layout

import koala.modifier.*

object LayoutStyle {
    val Image = Class("layout-image")
    val Gallery = Class("layout-gallery")
    val TopSectionHeading = Class("top-section-heading")
}

// language="CSS"
val LayoutStyleCss get() = with(LayoutStyle) { """
$Image {
    margin: auto;
    overflow: clip;
}

$Gallery {
    display: grid;
    grid-template-columns: repeat(var(${Css.ColumnCount.identifier}), minmax(0, 1fr));
    gap: ${KoalaVar.Unit};
}

$TopSectionHeading {
    position: relative;
}
""" }
