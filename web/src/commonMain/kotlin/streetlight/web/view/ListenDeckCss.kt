package streetlight.web.view

import koala.modifier.*

object ListenDeckStyle {
    val Deck = Class("listen-deck")
    val Idle = Deck.withBemModifier("idle")
    val Row = Deck.withBemElement("row")
    val Time = Deck.withBemElement("time")
    val Caption = Deck.withBemElement("caption")
    val Findings = Class("findings")
    val Finding = Findings.withBemElement("finding")
    val Found = Finding.withBemModifier("found")
    val Listening = Finding.withBemModifier("listening")
    val Mark = Findings.withBemElement("mark")
    val Heard = Findings.withBemElement("heard")
    val Wave = Class("take-wave")
    val Canvas = Wave.withBemElement("canvas")
    val Live = Wave.withBemModifier("live")
    val Playhead = Wave.withBemElement("playhead")

    /** Where the playhead stands across the take, from 0 to 1, or unset while nothing plays. */
    const val AtVar = "--take-at"
}

//language="CSS"
val ListenDeckCss get() = with(ListenDeckStyle) { """

/* where the take is made and played: the mic alone while idle, then a row of its button, its wave and its length */
$Deck {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: calc(${KoalaVar.Unit} * 1.5);
}

$Idle { align-items: center; padding-block: calc(${KoalaVar.Unit} * 2); }

$Row {
    display: flex;
    align-items: center;
    gap: calc(${KoalaVar.Unit} * 2);
    width: 100%;

    > $Wave { flex: 1; }
}

$Time {
    min-width: calc(${KoalaVar.Unit} * 7);
    font-size: 1.25rem;
    font-variant-numeric: tabular-nums;
    text-align: end;
}

$Caption { color: ${KoalaVar.InkDim}; }

/* a line for each step of the analysis, dim until it is found */
$Findings {
    display: grid;
    gap: calc(${KoalaVar.Unit} / 2);
    width: 100%;
}

$Finding {
    display: grid;
    grid-template-columns: calc(${KoalaVar.Unit} * 3) calc(${KoalaVar.Unit} * 12) 1fr;
    align-items: center;
    padding: calc(${KoalaVar.Unit} * 0.75) calc(${KoalaVar.Unit} * 1.5);
    border-radius: ${KoalaVar.CurveUnit};
    background: ${KoalaVar.ZenBg};
    color: ${KoalaVar.InkDisabled};
}

$Listening { color: ${KoalaVar.InkDim}; }
$Found     { color: ${KoalaVar.InkFg}; }
$Mark      { display: grid; place-items: center; color: rgb(${KoalaVar.Primary}); }
$Heard     { color: ${KoalaVar.InkDim}; }

/* the take's loudness across its width, in the text color, the accent while it records */
$Wave {
    position: relative;
    min-width: 0;
    height: calc(${KoalaVar.Unit} * 8);
    color: ${KoalaVar.InkDim};
    cursor: pointer;
}

$Live { color: rgb(${KoalaVar.Accent}); cursor: default; }

$Canvas {
    display: block;
    width: 100%;
    height: 100%;
}

/* the playhead shows only while the take plays */
$Playhead {
    position: absolute;
    inset-block: calc(${KoalaVar.Unit} / -2);
    inset-inline-start: calc(var($AtVar) * 100%);
    width: 2px;
    background: ${KoalaVar.InkFg};
    box-shadow: 0 0 6px ${KoalaVar.InkFg};
    display: none;
}

$Wave[style*="$AtVar"] $Playhead { display: block; }
""" }
