package streetlight.web.view

import koala.modifier.*

/** The height of a staff step in units, two to a staff space. */
const val STAFF_STEP_UNITS = 1.2

/** The width of a note's head in units. */
private const val HEAD_WIDTH_UNITS = 2.4

object MeasureStyle {
    val Strip = Class("measure-strip")
    val VocalStrip = Strip.withBemModifier("vocal")
    val Staff = Strip.withBemElement("staff")
    val Bar = Strip.withBemElement("bar")
    val Measure = Strip.withBemElement("measure")
    val PickupMeasure = Measure.withBemModifier("pickup")
    val Note = Strip.withBemElement("note")
    val Head = Strip.withBemElement("head")
    val CrossHead = Head.withBemModifier("cross")
    val OpenNote = Note.withBemModifier("open")
    val StemNote = Note.withBemModifier("stem")
    val OneFlagNote = Note.withBemModifier("one-flag")
    val TwoFlagNote = Note.withBemModifier("two-flag")
    val Dot = Strip.withBemElement("dot")
    val Ledger = Strip.withBemElement("ledger")
    val Accidental = Strip.withBemElement("accidental")
    val Syllable = Strip.withBemElement("syllable")
    val Slur = Strip.withBemElement("slur")
    val Sounding = Strip.withBemModifier("sounding")
    val Grabbable = Note.withBemModifier("grabbable")
    val ControlNote = Note.withBemModifier("control")
}

//language="CSS"
val MeasureCss get() = with(MeasureStyle) { """

$Strip {
    position: relative;
    display: flex;
}

/* one line of its text tall, which its syllables, placed out of the flow, cannot give it */
$VocalStrip {
    height: 1lh;

    /* room after the last line, clear of the edge below */
    &:last-child { margin-block-end: ${KoalaVar.Unit}; }
}

/* five lines a staff space apart, faded as one so they do not darken where the bars cross them */
$Staff {
    position: absolute;
    height: calc(${KoalaVar.Unit} * ${STAFF_STEP_UNITS * 8} + 2px);
    opacity: ${DisplayStyle.LowOpacity};
    overflow: clip;
    background: repeating-linear-gradient(to top, rgb(${KoalaVar.Ink}) 0 2px, transparent 2px calc(${KoalaVar.Unit} * ${STAFF_STEP_UNITS * 2}));
}

/* centered on its place, so a staff's ends each keep half a bar and two staffs meet in a whole one */
$Bar {
    position: absolute;
    inset-block: 0;
    width: 4px;
    translate: -2px 0;
    background: rgb(${KoalaVar.Ink});
}

$Measure { position: relative; }

/* hanging off the left of its strip, in the margin its pane keeps for it */
$PickupMeasure {
    position: absolute;
    inset-block: 0;
    right: 100%;
}

/* reaching from a chord's lowest head to its highest, centered on its onset so it sounds as the cursor meets its middle */
$Note {
    position: absolute;
    width: calc(${KoalaVar.Unit} * $HEAD_WIDTH_UNITS);
    height: var(--unit-2);
    translate: -50% 0;
}

$Head {
    position: absolute;
    inset-inline: 0;
    height: var(--unit-2);
    border-radius: 50%;
    background: var(--note-ink, rgb(${KoalaVar.Ink}));
}

$CrossHead { background: none; }

/* two bars crossing at the center, each the diagonal of a square as tall as the head */
$CrossHead::before, $CrossHead::after {
    content: "";
    position: absolute;
    top: 50%;
    left: 50%;
    width: calc(var(--unit-2) * 1.414);
    height: 2px;
    translate: -50% -50%;
    rotate: 45deg;
    background: var(--note-ink, rgb(${KoalaVar.Ink}));
}

$CrossHead::after { rotate: -45deg; }

$OpenNote $Head { background: none; }

/* a border thicker at the sides swells the stroke there */
$OpenNote $Head::before {
    content: "";
    position: absolute;
    inset: 0;
    border-radius: 50%;
    border-style: solid;
    border-color: var(--note-ink, rgb(${KoalaVar.Ink}));
    border-width: 2px 4px;
}

/* one bar through the head, painted only where it shows above and below, which leaves an open head clear */
$StemNote::after, $OneFlagNote::after, $TwoFlagNote::after {
    content: "";
    position: absolute;
    inset-block: -4px;
    inset-inline-start: 50%;
    width: 2px;
    translate: -50% 0;
    border-radius: 1px;
    background: linear-gradient(
        var(--note-ink, rgb(${KoalaVar.Ink})) 4px,
        transparent 4px calc(100% - 4px),
        var(--note-ink, rgb(${KoalaVar.Ink})) calc(100% - 4px)
    );
}

/* a flag centered on each end of the bar, wider for the shorter value */
$OneFlagNote::before, $TwoFlagNote::before {
    content: "";
    position: absolute;
    inset-block: -4px;
    inset-inline-start: 50%;
    width: 8px;
    translate: -50% 0;
    border-radius: 1px;
    border-block: 2px solid var(--note-ink, rgb(${KoalaVar.Ink}));
}

$TwoFlagNote::before { width: 12px; }

$Ledger {
    position: absolute;
    inset-inline: -4px;
    height: 2px;
    background: rgb(${KoalaVar.Ink});
    opacity: ${DisplayStyle.LowOpacity};
}

/* a note standing alone in a control, off the staff */
$ControlNote {
    position: relative;
    translate: none;
    margin: var(--unit-1) var(--unit-2);
}

$Accidental {
    position: absolute;
    inset-inline-end: 100%;
    bottom: var(--unit-1);
    translate: 0 50%;
    line-height: 1;
    color: var(--note-ink, rgb(${KoalaVar.Ink}));
}

/* its middle on the step it is placed at, starting where a head on its onset would, cut off where the next begins */
$Syllable {
    position: absolute;
    translate: calc(${KoalaVar.Unit} * ${-HEAD_WIDTH_UNITS / 2}) 50%;
    line-height: 1;
    white-space: nowrap;
    overflow-x: clip;
}

/* a note or syllable as it plays, inked in the primary color */
$Sounding {
    --note-ink: rgb(${KoalaVar.Primary});
    color: var(--note-ink);
}

/* the top of an ellipse, its border alone, thinning to nothing at the ends; its corners reach down to each end */
$Slur {
    position: absolute;
    border-top: 2px solid rgb(${KoalaVar.Ink});
}

$Dot {
    position: absolute;
    inset-inline-start: calc(100% + var(--unit-1) / 2);
    bottom: var(--unit-1);
    width: 6px;
    aspect-ratio: 1;
    translate: 0 50%;
    border-radius: 50%;
    background: var(--note-ink, rgb(${KoalaVar.Ink}));
}
"""}
