package koala.component

import koala.modifier.*

object BleedStyle {
    val Bleed = Class("bleed")
}

// language="CSS"
val BleedCss get() = with(BleedStyle) { """
/* the card background, flat across its positioned box and fading out past it, behind the content around it */
$Bleed {
    position: absolute;
    z-index: -1;
    top: 50%;
    left: 50%;
    width: 150%;
    height: var(--unit-64);
    translate: -50% -50%;
    background: rgba(var(--paper), .6);
    mask-image: radial-gradient(closest-side, black 75%, transparent);
    pointer-events: none;
    /* view-transition-name: match-element; */
    /* animation: bleed-in calc(var(--magic-interval) * 2) var(--magic-easing); */
}

@keyframes bleed-in {
    from { scale: ${MagicStyle.InitialScale}; }
}
""" }
