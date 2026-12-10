package streetlight.web.view

import koala.modifier.*

object OverviewStyle {
    val Grid = Class("overview-grid")
    val Cells = Class("overview-cells")
    val Section = Cells.withBemElement("section")
    val Line = Cells.withBemElement("line")
    val Cell = Cells.withBemElement("cell")
    val Rest = Cell.withBemModifier("rest")

    /** The gap between the sections of a row, in pixels. */
    const val SECTION_GAP_PX = 4
}

//language="CSS"
val OverviewCss get() = with(OverviewStyle) { """

/* one grid holds every row, so the labels share a column and the cells of each row share the same width; a label
   sits by its row's first line */
$Grid {
    display: grid;
    grid-template-columns: max-content minmax(0, 1fr);
    align-items: start;
    gap: 2px var(--unit-2);
}

/* each section takes a share of the row by its measures, set on the section, so the rows line up section by section;
   it stacks a line per level, and each cell takes a share of its line the same way */
$Cells   { display: flex; gap: ${SECTION_GAP_PX}px; }
$Section { display: flex; flex-direction: column; gap: 2px; }
$Line    { display: flex; gap: 2px; }
$Cells > *, $Line > * { min-width: 0; }

$Cell {
    padding: 2px var(--unit-1);
    border-radius: 2px;
    text-align: start;
}

$Rest { box-shadow: inset 0 0 0 1px rgba(${KoalaVar.Ink}, ${DisplayStyle.GhostOpacity}); }
""" }
