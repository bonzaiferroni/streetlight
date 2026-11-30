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
    gap: var(--unit-1);
}

$TopSectionHeading {
    position: relative;
    isolation: isolate;
}

/* the card background, flat across the section and fading out in the bleed past it */
$TopSectionHeading::before {
    content: "";
    position: absolute;
    z-index: -1;
    top: 50%;
    left: 50%;
    width: 150%;
    height: var(--unit-64);
    translate: -50% -50%;
    background: radial-gradient(closest-side, rgba(var(--paper), .6) 75%, transparent);
    pointer-events: none;
}
""" }
