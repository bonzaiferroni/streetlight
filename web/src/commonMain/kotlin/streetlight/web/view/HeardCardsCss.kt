package streetlight.web.view

import koala.modifier.*

object HeardCardStyle {
    val Grid = Class("heard-cards")
    val Card = Class("heard-card")
    val Wide = Card.withBemModifier("wide")
    val Head = Card.withBemElement("head")
    val Label = Card.withBemElement("label")
    val Note = Card.withBemElement("note")
    val Value = Card.withBemElement("value")
    val Certainty = Card.withBemElement("certainty")
    val Others = Card.withBemElement("others")
    val Strip = Card.withBemElement("strip")
    val Block = Card.withBemElement("block")
    val Picked = Block.withBemModifier("picked")
    val Detail = Card.withBemElement("detail")
    val Chart = Card.withBemElement("chart")
    val Bar = Card.withBemElement("bar")
    val Track = Card.withBemElement("track")
    val BeatDot = Card.withBemElement("beat-dot")
    val Beat = BeatDot.withBemModifier("beat")
    val Downbeat = BeatDot.withBemModifier("downbeat")

    /** The color of a section, as the name of a theme color's channels. */
    const val HueVar = "--section-hue"

    /** How sure a guess is, from 0 to 1. */
    const val CertaintyVar = "--certainty"
}

//language="CSS"
val HeardCardsCss get() = with(HeardCardStyle) { """

/* what the take was heard to hold, two cards to a row, the wide ones across both */
$Grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: calc(${KoalaVar.Unit} * 2);
}

@media (max-width: 40rem) {
    $Grid { grid-template-columns: 1fr; }
}

$Card {
    display: flex;
    flex-direction: column;
    gap: calc(${KoalaVar.Unit} * 1.25);
    padding: calc(${KoalaVar.Unit} * 2) calc(${KoalaVar.Unit} * 2.5);
    border: ${KoalaVar.OutlineLow};
    border-radius: ${Curves(1.5)};
    background: ${KoalaVar.ZenBg};
}

$Wide { grid-column: 1 / -1; }

$Head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: ${KoalaVar.Unit};
}

$Label {
    font-size: 0.8rem;
    font-weight: 500;
    letter-spacing: 0.06em;
    text-transform: uppercase;
    color: ${KoalaVar.InkDisabled};
}

$Note  { color: ${KoalaVar.InkDisabled}; font-variant-numeric: tabular-nums; }
$Value { font-size: 1.6rem; }

/* a bar filled as far as the guess is sure, beside the words for it */
$Certainty {
    display: flex;
    align-items: center;
    gap: calc(${KoalaVar.Unit} * 1.25);
    color: ${KoalaVar.InkDim};
    font-size: 0.85rem;

    &::before {
        content: "";
        width: calc(${KoalaVar.Unit} * 10);
        height: 4px;
        border-radius: 2px;
        background: linear-gradient(90deg, rgb(${KoalaVar.Primary}) calc(var($CertaintyVar) * 100%), ${KoalaVar.OutlineMidFg} 0);
    }
}

$Others { display: flex; flex-wrap: wrap; gap: calc(${KoalaVar.Unit} * 0.75); }

/* the sections as blocks in their order, each as wide as it is long, in its color */
$Strip { display: flex; gap: 3px; }

$Block {
    flex-basis: 0;
    min-width: calc(${KoalaVar.Unit} * 3);
    padding: calc(${KoalaVar.Unit} * 0.6) calc(${KoalaVar.Unit} * 0.5);
    border-radius: ${KoalaVar.CurveUnit};
    background: rgb(var($HueVar), 0.3);
    color: ${KoalaVar.InkFg};
    font-weight: 600;
    text-align: center;
    cursor: pointer;
    /* the label's column shrinks with the block, so a name too long for it ends in an ellipsis */
    grid-template-columns: minmax(0, 1fr);

    & > span { overflow: hidden; text-overflow: ellipsis; }

    &:hover { background: rgb(var($HueVar), 0.45); }
}

$Picked, $Picked:hover { background: rgb(var($HueVar)); color: ${KoalaVar.PaperBg}; }

$Detail {
    display: flex;
    flex-direction: column;
    gap: ${KoalaVar.Unit};
    padding-inline-start: calc(${KoalaVar.Unit} * 1.5);
    border-inline-start: 3px solid rgb(var($HueVar));
}

$Chart { display: flex; flex-wrap: wrap; font-variant-numeric: tabular-nums; }

$Bar {
    min-width: calc(${KoalaVar.Unit} * 8);
    padding: calc(${KoalaVar.Unit} * 0.3) calc(${KoalaVar.Unit} * 1.25);
    border-inline-start: 1px solid ${KoalaVar.OutlineMidFg};
    color: ${KoalaVar.InkDim};
}

$Track {
    display: grid;
    grid-template-columns: calc(${KoalaVar.Unit} * 12) 1fr auto;
    align-items: center;
    padding: calc(${KoalaVar.Unit} * 0.75) calc(${KoalaVar.Unit} * 1.5);
    border-radius: ${KoalaVar.CurveUnit};
    background: ${KoalaVar.ZenBg};
}

/* a dot that flashes on each beat while the take plays with clicks, gold on the first of a bar */
$BeatDot {
    width: ${KoalaVar.Unit};
    height: ${KoalaVar.Unit};
    border-radius: 50%;
    background: rgb(${KoalaVar.Primary});
    opacity: 0.25;
}

$Downbeat { background: rgb(${KoalaVar.Gold}); }
$Beat { animation: heard-beat ${MagicStyle.MagicInterval} ease-out; }

@keyframes heard-beat {
    from { opacity: 1; transform: scale(1.4); }
}
""" }
