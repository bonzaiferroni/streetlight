package streetlight.web.view

import koala.modifier.*

object LaneStyle {
    val Row = Class("lane-row")
    val Lane = Class("lane")
    val Selected = Row.withBemModifier("selected")
    val Meta = Row.withBemElement("meta")
    val Toggles = Meta.withBemElement("toggles")
    val Content = Class("lane-content")
    val Section = Content.withBemElement("section")
    val SectionLabel = Section.withBemElement("label")
    val LeadIn = Content.withBemElement("lead-in")
    val RepeatSection = Section.withBemModifier("repeat")
    val CursorOverlay = Class("lane-cursor-overlay")
    val NoteCursor = Content.withBemElement("note-cursor")
}

//language="CSS"
val LaneCss get() = with(LaneStyle) { """

$Row { display: grid; grid-template-columns: minmax(0, 1fr); }

$Meta {
    padding: ${KoalaVar.Unit} ${KoalaVar.Unit} 0;
    text-align: center;
}

$Toggles {
    display: flex;
    justify-content: center;
    gap: ${KoalaVar.Unit};
}

$Content {
    position: relative;
    overflow: clip;
    display: grid;
    grid-template-columns: minmax(0, 1fr);
}

/* the outline is painted with the background, so the staff draws over it and it takes no room from the timeline's scale */
$Lane {
    border-radius: ${Units(2)};
    box-shadow: inset 0 0 0 1px rgba(var(--ink), ${DisplayStyle.GhostOpacity});
}

$Selected $Lane { background: var(--primary-card-bg); }

$Selected $Meta { color: var(--primary-fg); }

/* only a selected lane's notes take the pointer, so a touch anywhere else still scrolls */
$Selected ${MeasureStyle.Grabbable} {
    cursor: grab;
    touch-action: none;
}

/* every section shares the one cell, offset along it to its place in the window, so the tallest gives the lane its
   height; a unit of room above the label, which with the label's height makes the three units above its staff */
$Section {
    grid-area: 1 / 1;
    position: relative;
    padding-block-start: ${KoalaVar.Unit};
}

/* below the height of the labels, level with the measures of the sections */
$LeadIn {
    position: absolute;
    inset-block: ${Units(3)} 0;
}

$SectionLabel {
    height: ${Units(2)};
    line-height: 1;
    padding-inline: ${KoalaVar.Unit};
    overflow: clip;
    white-space: nowrap;
    text-transform: uppercase;
    opacity: 0.5;
}

$RepeatSection ${MeasureStyle.Note}, $RepeatSection ${MeasureStyle.Syllable} { opacity: 0.6; }

/* above the sections, and clear of the pointer so a drag stays on its note */
$NoteCursor {
    position: absolute;
    inset: 0;
    pointer-events: none;
    --note-ink: var(--primary-fg);
}

$CursorOverlay {
    position: absolute;
    inset: 0;
    overflow: clip;
    pointer-events: none;
}

/* the meta panel moves beside the lane where there is room for it */
@media (min-width: 600px) {
    $Row {
        grid-template-columns: ${Units(16)} minmax(0, 1fr);
        column-gap: ${KoalaVar.Unit};
    }

    $Meta {
        padding: ${KoalaVar.Unit};
        text-align: start;
    }

    $Toggles { justify-content: start; }

    $CursorOverlay { inset-inline-start: calc(${Units(16)} + ${KoalaVar.Unit}); }
}
"""}
