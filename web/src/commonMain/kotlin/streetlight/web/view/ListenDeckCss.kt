package streetlight.web.view

import koala.modifier.*

object ListenDeckStyle {
    val Wave = Class("take-wave")
    val Canvas = Wave.withBemElement("canvas")
    val Live = Wave.withBemModifier("live")
    val Playhead = Wave.withBemElement("playhead")

    /** Where the playhead stands across the take, from 0 to 1, or unset while nothing plays. */
    const val AtVar = "--take-at"
}

//language="CSS"
val ListenDeckCss get() = with(ListenDeckStyle) { """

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
