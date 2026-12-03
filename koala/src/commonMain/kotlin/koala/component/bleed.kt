package koala.component

import koala.modifier.*
import koala.svgOf

object BleedStyle {
    val Bleed = Class("bleed")
}

// language="CSS"
val BleedCss get() = with(BleedStyle) { """
/* the card background, flat across its positioned box and fading out past it, behind the content around it */
$Bleed {
    position: absolute;
    z-index: -1;
    /* past each side by half the box's width again, and 30 units above and below */
    inset: calc(${KoalaVar.Unit} * -30) -25%;
    background: rgba(${KoalaVar.Paper}, .4);
    /* the cutout frames what's under the box a unit out, its top corners round with the tabs' top, a unit out */
    --cut-width: calc(100% / 1.5 + ${KoalaVar.Unit} * 2);
    --cut-height: calc(${KoalaVar.Unit} * 30);
    --cut-radius: calc(24px * ${KoalaVar.Curve} + ${KoalaVar.Unit});
    --cut-corner-y: calc(100% - var(--cut-height) + var(--cut-radius));
    /* the glow, less the cutout: its body, the strip between its top corners, and each corner */
    mask-image:
        radial-gradient(closest-side, black 75%, transparent),
        linear-gradient(black, black),
        linear-gradient(black, black),
        radial-gradient(circle var(--cut-radius) at calc(50% - var(--cut-width) / 2 + var(--cut-radius)) var(--cut-corner-y), black calc(100% - 1px), transparent),
        radial-gradient(circle var(--cut-radius) at calc(50% + var(--cut-width) / 2 - var(--cut-radius)) var(--cut-corner-y), black calc(100% - 1px), transparent);
    mask-size:
        100% 100%,
        var(--cut-width) calc(var(--cut-height) - var(--cut-radius)),
        calc(var(--cut-width) - var(--cut-radius) * 2) var(--cut-height),
        100% 100%,
        100% 100%;
    mask-position: center, bottom, bottom, center, center;
    mask-repeat: no-repeat;
    mask-composite: subtract, add, add, add, add;
    pointer-events: none;
    /* view-transition-name: match-element; */
    /* animation: bleed-in calc(${MagicStyle.MagicInterval} * 2) ${MagicStyle.MagicEasing}; */
}

/* the guilloche field, in the sky's color, clear at the center and faded again by the glow's mask */
$Bleed::before {
    content: "";
    position: absolute;
    inset: 0;
    background: ${KoalaVar.SkyFg};
    mask:
        url(${svgOf("guilloche-weave")}) center / cover,
        radial-gradient(closest-side, transparent 20%, black 70%);
    mask-composite: intersect;
}

@keyframes bleed-in {
    from { scale: ${MagicStyle.InitialScale}; }
}
""" }
