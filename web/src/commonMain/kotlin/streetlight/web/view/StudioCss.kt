package streetlight.web.view

import koala.modifier.*

object StudioStyle {
    val Track = Class("studio-track")
    val Timeline = Class("studio-timeline")
    val WindowRegion = Timeline.withBemElement("window-region")
    val WindowEdge = Timeline.withBemElement("window-edge")
    val CursorHandle = Timeline.withBemElement("cursor-handle")
    val Lane = Class("studio-lane")
    val Extent = Lane.withBemElement("extent")
    val Waveform = Lane.withBemElement("waveform")
    val Stage = Class("studio-stage")
    val CursorOverlay = Stage.withBemElement("cursor-overlay")
    val CursorLine = Stage.withBemElement("cursor-line")
    val Panes = Class("notation-panes")
    val PanesGrid = Panes.withBemElement("grid")
    val SplitPanes = PanesGrid.withBemModifier("split")
    val TextPane = Panes.withBemElement("text")
    val NotesPane = Panes.withBemElement("notes")
    val ErrorsPane = Panes.withBemElement("errors")
    val ChordGrid = Class("chord-grid")
    val ChordSquare = ChordGrid.withBemElement("square")
    val StrumRow = Class("strum-row")
    val StrumSlot = StrumRow.withBemElement("slot")
    val PulseSlot = StrumSlot.withBemModifier("pulse")
}

//language="CSS"
val StudioCss get() = with(StudioStyle) { """
    
$Timeline { position: relative; touch-action: none; min-height: ${Units(4)}; }
$Lane     { position: relative; touch-action: pan-y; }
$Extent   { position: absolute; inset-block: 0; }

$Waveform {
    position: absolute;
    inset: 0;
    width: 100%;
    height: 100%;
}

$WindowRegion {
    position: absolute;
    inset-block: 0;
    background: color-mix(in srgb, ${KoalaVar.AccentFg} 25%, transparent);
    cursor: grab;
}

$WindowEdge {
    position: absolute;
    inset-block: 0;
    inset-inline-end: 0;
    width: var(--unit-2);
    background: ${KoalaVar.AccentFg};
    cursor: ew-resize;
}

$Track {
    display: grid;
    grid-template-columns: ${Units(16)} minmax(0, 1fr);
    column-gap: var(--unit-1);
}

$CursorHandle {
    position: absolute;
    top: 50%;
    width: var(--unit-2);
    aspect-ratio: 1;
    translate: -50% -50%;
    border-radius: 50%;
    background: ${KoalaVar.PrimaryFg};
    cursor: grab;
}

$Stage { position: relative; }

/* over the lane column of every track, past its panel and gap */
$CursorOverlay {
    position: absolute;
    inset-block: 0;
    inset-inline: calc(${Units(16)} + var(--unit-1)) 0;
    overflow: clip;
    pointer-events: none;
}

$CursorLine {
    position: absolute;
    inset-block: 0;
    width: 1px;
    background: ${KoalaVar.PrimaryFg};
}

/* the panes measure the editor's own width, which a drawer narrows below the screen's */
$Panes { container-type: inline-size; }

$PanesGrid {
    display: grid;
    grid-template-columns: minmax(0, 1fr);
    align-items: start;
    gap: ${KoalaVar.Unit};
}

/* with room, the text and its errors on the left and the notes beside them */
@container (min-width: 960px) {
    $SplitPanes {
        grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
        grid-template-rows: auto 1fr;
        grid-template-areas:
            "text notes"
            "errors notes";
    }

    $SplitPanes $TextPane { grid-area: text; }
    $SplitPanes $NotesPane { grid-area: notes; }
    $SplitPanes $ErrorsPane { grid-area: errors; }
}

/* a row of chords on each root, every toggle one size whatever its label */
$ChordGrid {
    display: grid;
    grid-template-columns: repeat(7, ${Units(7)});
}

/* its label set as a switch's pill sets it, keeping its case */
$ChordSquare {
    display: grid;
    place-items: center;
    height: ${Units(3)};
    background: ${KoalaVar.VoidBg};
    font-weight: ${ButtonStyle.BtnFontWeight};

    &[aria-pressed="true"] {
        background: color-mix(in srgb, ${KoalaVar.PrimaryButtonBg} 50%, ${KoalaVar.VoidBg});
        color: ${KoalaVar.WhiteFg};
        text-shadow: ${ButtonStyle.BtnTextShadow};
    }

    /* a chord its notes hold, its lane kept */
    &[aria-disabled="true"] {
        background: ${KoalaVar.PrimaryButtonBg};
        cursor: default;
    }
}

$StrumRow {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: minmax(0, 1fr);
    height: ${Units(3)};
}

$StrumSlot {
    display: grid;
    place-items: center;
    font-weight: ${ButtonStyle.BtnFontWeight};

    &[aria-pressed="true"] {
        background: color-mix(in srgb, ${KoalaVar.PrimaryButtonBg} 50%, ${KoalaVar.VoidBg});
        color: ${KoalaVar.WhiteFg};
        text-shadow: ${ButtonStyle.BtnTextShadow};
    }
}

$PulseSlot { border-inline-start: 1px solid rgba(${KoalaVar.Ink}, 0.3); }
"""}
