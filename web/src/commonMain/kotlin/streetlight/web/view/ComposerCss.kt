package streetlight.web.view

import koala.modifier.*

object ComposerStyle {
    val Composer = Class("composer")
    val Dragging = Composer.withBemModifier("dragging")
    val Shelf = Composer.withBemElement("shelf")
    val Grab = Composer.withBemElement("grab")
    val Lifted = Grab.withBemModifier("lifted")
    val Ghost = Composer.withBemElement("ghost")
    val Fit = Composer.withBemElement("fit")
}

//language="CSS"
val ComposerCss get() = with(ComposerStyle) { """

/* the width a motif takes its share of, the grid's, wherever the shelf sits within it */
$Composer { container-type: inline-size; }

/* motifs keep the width they would take in the grid, wrapping to new lines */
$Shelf {
    display: flex;
    flex-wrap: wrap;
    justify-content: center;
    gap: ${OverviewStyle.SECTION_GAP_PX}px;
}

/* the pointer drags a motif, so touch neither scrolls nor zooms from it */
$Grab {
    cursor: grab;
    touch-action: none;
}

/* the composer holds the pointer through a drag, so its cursor is the one shown */
$Dragging { cursor: grabbing; }

$Lifted { opacity: ${DisplayStyle.GhostOpacity}; }

/* follows the pointer by its transform, above the page and out of the pointer's way */
$Ghost {
    position: fixed;
    top: 0;
    left: 0;
    z-index: 1;
    pointer-events: none;
}

/* the room of a section the dragged motif fits, whether empty or after what it plays */
$Fit ${OverviewStyle.Rest} { background: ${KoalaVar.SuccessBg}; }
""" }
