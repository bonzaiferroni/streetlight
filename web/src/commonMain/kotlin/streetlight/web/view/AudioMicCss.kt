package streetlight.web.view

import koala.modifier.*

object AudioMicStyle {
    val Card = Class("audio-mic")
    val Play = Class("audio-mic-play")
    val Screen = Class("audio-mic-screen")
    val Live = Screen.withBemModifier("live")
    val Hint = Screen.withBemElement("hint")
    val Time = Screen.withBemElement("time")
    val Status = Screen.withBemElement("status")
}

//language="CSS"
val AudioMicCss get() = with(AudioMicStyle) { """

/* a pill, its left end curving around the record button: half the button's 8 units and 1 of padding */
$Card {
    border-radius: calc(${KoalaVar.Unit} * 5);
}

/* leaves no gap while there is nothing to play */
$Play:empty { display: none; }

/* the readout of a mic: a hint before the first recording, then the recording as it is made and played */
$Screen {
    position: relative;
    flex: 1;
    min-width: 0;
    height: calc(${KoalaVar.Unit} * 8);
    border-radius: ${KoalaVar.CurveUnit};
    background: ${KoalaVar.VoidBg};
    overflow: clip;
}

/* the line of silence a recording grows along */
$Live::before {
    content: "";
    position: absolute;
    inset-inline: 0;
    top: calc(50% - 0.5px);
    height: 1px;
    background: rgb(${KoalaVar.Accent}, 0.4);
}

$Hint {
    display: grid;
    place-items: center;
    height: calc(${KoalaVar.Unit} * 8);
    padding-inline: ${KoalaVar.Unit};
    color: ${KoalaVar.InkDim};
    font-size: 0.875rem;
    line-height: 1.25;
    text-align: center;
}

$Time, $Status {
    position: absolute;
    inset-inline-end: ${KoalaVar.Unit};
    color: ${KoalaVar.InkDim};
    font-size: 0.75rem;
    font-variant-numeric: tabular-nums;
    pointer-events: none;
}

$Time { inset-block-end: 0; }

$Status { inset-block-start: 2px; }
""" }
