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
    --cut-gap: 0px;
    /* the glow, less the cutout */
    mask-image: radial-gradient(closest-side, black 75%, transparent), var(--cut-images);
    mask-size: 100% 100%, var(--cut-sizes);
    mask-position: center, var(--cut-positions);
    mask-repeat: no-repeat;
    mask-composite: subtract, add, add, add, add;
    pointer-events: none;
    /* view-transition-name: match-element; */
    /* animation: bleed-in calc(${MagicStyle.MagicInterval} * 2) ${MagicStyle.MagicEasing}; */
}

/* the cutout grown by --cut-gap, as mask layers: the strip between its top corners, its full-height strip, and each
   corner; declared on each element that masks with it, so each reads its own gap */
$Bleed, $Bleed::before {
    --cut-images:
        linear-gradient(black, black),
        linear-gradient(black, black),
        radial-gradient(circle calc(var(--cut-radius) + var(--cut-gap)) at calc(50% - var(--cut-width) / 2 + var(--cut-radius)) var(--cut-corner-y), black calc(100% - 1px), transparent),
        radial-gradient(circle calc(var(--cut-radius) + var(--cut-gap)) at calc(50% + var(--cut-width) / 2 - var(--cut-radius)) var(--cut-corner-y), black calc(100% - 1px), transparent);
    --cut-sizes:
        calc(var(--cut-width) + var(--cut-gap) * 2) calc(var(--cut-height) - var(--cut-radius)),
        calc(var(--cut-width) - var(--cut-radius) * 2) calc(var(--cut-height) + var(--cut-gap)),
        100% 100%,
        100% 100%;
    --cut-positions: bottom, bottom, center, center;
}

/* the guilloche field, in the sky's color, clear at the center and meeting the outline at the cutout's edge, and faded again
   by the glow's mask */
$Bleed::before {
    content: "";
    position: absolute;
    inset: 0;
    /* broad rings of the sky's color at --shimmer-a and a fainter, narrower one at --shimmer-b, over the sky's color */
    background:
        radial-gradient(closest-side, transparent calc(var(--shimmer-a) - 50%), rgb(from ${KoalaVar.SkyFg} r g b / calc(alpha * .8)) var(--shimmer-a), transparent calc(var(--shimmer-a) + 50%)),
        radial-gradient(closest-side, transparent calc(var(--shimmer-b) - 35%), rgb(from ${KoalaVar.SkyFg} r g b / calc(alpha * .6)) var(--shimmer-b), transparent calc(var(--shimmer-b) + 35%)),
        ${KoalaVar.SkyFg};
    --cut-gap: 2px;
    mask-image: url(${svgOf("guilloche-weave")}), radial-gradient(closest-side, transparent 10%, black 35%), var(--cut-images);
    mask-size: cover, 100% 100%, var(--cut-sizes);
    mask-position: center, center, var(--cut-positions);
    mask-repeat: no-repeat;
    mask-composite: intersect, subtract, add, add, add, add;
}

/* the shimmer's rings rest out of sight, and run out from the center without rest unless the viewer prefers reduced
   motion, each from just inside the center to just past the edge, at rates that meet again only every 51s */
@property --shimmer-a { syntax: '<percentage>'; inherits: false; initial-value: -50%; }
@property --shimmer-b { syntax: '<percentage>'; inherits: false; initial-value: -35%; }

@media (prefers-reduced-motion: no-preference) {
    $Bleed::before { animation: bleed-shimmer-a 6s linear infinite, bleed-shimmer-b 8.5s linear infinite; }
}

@keyframes bleed-shimmer-a {
    from { --shimmer-a: -50%; }
    to   { --shimmer-a: 150%; }
}

@keyframes bleed-shimmer-b {
    from { --shimmer-b: -35%; }
    to   { --shimmer-b: 135%; }
}

/* the cutout's edge, its top and sides, just outside it and faded by the glow's mask */
$Bleed::after {
    content: "";
    position: absolute;
    bottom: 0;
    left: calc(50% - var(--cut-width) / 2 - 2px);
    /* content-box, as the reset's box-sizing reaches no pseudo-element: the content is the cutout, the border outside it */
    width: var(--cut-width);
    height: var(--cut-height);
    border: ${KoalaVar.OutlineLow};
    border-bottom: none;
    border-radius: calc(var(--cut-radius) + 2px) calc(var(--cut-radius) + 2px) 0 0;
}

@keyframes bleed-in {
    from { scale: ${MagicStyle.InitialScale}; }
}
""" }
