package koala.modifier

/** The timing and scale of Koala's transitions. */
object MagicStyle {
    const val Interval = 222
    const val InitialScale = .8
}

val Magic = Class("magic")
val Transitioner = Class("transitioner")
val TransitionNameMatchElement = Class("transition-name-match-element")
val Transitioning = Class("transitioning")
val Dummy = Class("dummy")
val Reveal = Class("reveal")
val Hide = Class("hide")
val Blur = Class("blur")
val SlideLeft = Class("slide-left")
val SlideUp = Class("slide-up")
val SlideRight = Class("slide-right")
val SlideDown = Class("slide-down")
val Scale = Class("scale")

val AutoMagic = Class("auto-magic")
val FadeIn = Class("fade-in")
val FocusInSlow = Class("focus-in-slow")
val FadeOut = Class("fade-out")
val ScaleOut = Class("scale-out")
val ScaleIn = Class("scale-in")
val ParticleRay = Class("particle-ray")
val IsBusy = Class("is-busy")

// language="CSS"
val MagicCss get() = with (MagicStyle) { """
:root {
    --magic-interval: ${Interval}ms;
    --magic-interval-slow: calc(var(--magic-interval) * 4);
    --magic-easing: ease-in-out;
    --magic-cubic-bounce: cubic-bezier(0.34, 1.56, 0.64, 1);
    --magic-blur: blur(6px);
    --slide-left-initial: translate(20px, 0px);
    --slide-right-initial: translate(-20px, 0px);
    --slide-up-initial: translate(0px, 20px);
    --slide-down-initial: translate(0px, -20px);
    --glow-shadow-infinite: glow-shadow 9s infinite linear;
    --anti-shadow-infinite: anti-shadow 9s infinite linear;
    --glow-background-infinite: glow-background 10s infinite linear;
    --glow-background-short: glow-background 3s linear;
    --glow-flash-short: glow-flash 3s linear;

    --transition-opacity: opacity var(--magic-interval) var(--magic-easing);
    --transition-transform: transform var(--magic-interval) var(--magic-easing);
    --transition-transform-bounce: transform var(--magic-interval) var(--magic-cubic-bounce);
    --transition-border-radius: border-radius var(--magic-interval) var(--magic-easing);
    --transition-filter: filter var(--magic-interval) var(--magic-easing);
    --transition-background-color: background-color var(--magic-interval) var(--magic-easing);
    --transition-backdrop-filter: backdrop-filter var(--magic-interval) var(--magic-easing);
    --transition-height: height var(--magic-interval) var(--magic-easing);
    --transition-width: width var(--magic-interval) var(--magic-easing);
    --transition-color: color var(--magic-interval) var(--magic-easing);
    --transition-outline-color: outline-color var(--magic-interval) var(--magic-easing);
    --transition-box-shadow: box-shadow var(--magic-interval) var(--magic-easing);
    --transition-visibility: visibility var(--magic-interval) var(--magic-easing);
    --transition-background: background var(--magic-interval) var(--magic-easing);
    --transition-opacity-slow: opacity var(--magic-interval-slow) var(--magic-easing);
    --transition-filter-slow: filter var(--magic-interval-slow) var(--magic-easing);
}

$GlowShadow {
    animation: var(--glow-shadow-infinite);
}

:root:not($DayTheme) $AntiShadow {
    animation: var(--anti-shadow-infinite);
}

$GlowBackground {
    animation: var(--glow-background-infinite);
}

@keyframes anti-shadow {
    0%   { filter: drop-shadow(0 3px 1px black); }
    25%  { filter: drop-shadow(0 3px 1px black); }
    40%  { filter: drop-shadow(-1px 3px 1px black); }
    65%  { filter: drop-shadow(0 3px 1px black); }
    80%  { filter: drop-shadow(1px 3px 2px black); }
    100% { filter: drop-shadow(0 3px 1px black); }
}

@keyframes glow-shadow {
    0%   { filter: drop-shadow(0 0 2px rgb(${KoalaVar.RhoRgb})); }
    25%  { filter: drop-shadow(0 -1px 3px rgb(${KoalaVar.BetaRgb})); }
    40%  { filter: drop-shadow(1px 0 1px rgb(${KoalaVar.RhoRgb})); }
    65%  { filter: drop-shadow(0 -1px 2px rgb(${KoalaVar.GammaRgb})); }
    80%  { filter: drop-shadow(-1px 0 1px rgb(${KoalaVar.BetaRgb})); }
    100% { filter: drop-shadow(0 0 2px rgb(${KoalaVar.RhoRgb})); }
}

@keyframes glow-background {
    0%   { background-color: rgb(${KoalaVar.RhoRgb}); }
    25%  { background-color: rgb(${KoalaVar.BetaRgb}); }
    40%  { background-color: rgb(${KoalaVar.RhoRgb}); }
    65%  { background-color: rgb(${KoalaVar.GammaRgb}); }
    80%  { background-color: rgb(${KoalaVar.BetaRgb}); }
    100% { background-color: rgb(${KoalaVar.RhoRgb}); }
}

@keyframes glow-flash {
    0%   {
        box-shadow:
                inset 0 0 20px rgba(${KoalaVar.GammaRgb}, 0),
                inset 0 0 20px rgba(${KoalaVar.BetaRgb}, 0),
                inset 0 0 20px rgba(${KoalaVar.RhoRgb}, 0);
    }
    20%  {
        box-shadow:
                inset -15px -10px 30px rgba(${KoalaVar.GammaRgb}, .3),
                inset 20px 5px 25px rgba(${KoalaVar.BetaRgb}, .2),
                inset -5px 15px 20px rgba(${KoalaVar.RhoRgb}, .1);
    }
    45%  {
        box-shadow:
                inset -30px 15px 50px rgba(${KoalaVar.GammaRgb}, .5),
                inset 35px -20px 45px rgba(${KoalaVar.BetaRgb}, .45),
                inset 10px 30px 40px rgba(${KoalaVar.RhoRgb}, .35);
    }
    65%  {
        box-shadow:
                inset 20px 25px 45px rgba(${KoalaVar.GammaRgb}, .35),
                inset -25px -30px 50px rgba(${KoalaVar.BetaRgb}, .4),
                inset -20px 10px 45px rgba(${KoalaVar.RhoRgb}, .5);
    }
    85%  {
        box-shadow:
                inset 10px -15px 30px rgba(${KoalaVar.GammaRgb}, .15),
                inset -10px 20px 25px rgba(${KoalaVar.BetaRgb}, .2),
                inset 15px -5px 30px rgba(${KoalaVar.RhoRgb}, .15);
    }
    100% {
        box-shadow:
                inset 0 0 20px rgba(${KoalaVar.GammaRgb}, 0),
                inset 0 0 20px rgba(${KoalaVar.BetaRgb}, 0),
                inset 0 0 20px rgba(${KoalaVar.RhoRgb}, 0);
    }
}

/* slow spin */

@keyframes loop-spin {
    from { transform: rotate(0deg); }
    to   { transform: rotate(360deg); }
}

$SpinLoop {
    animation: loop-spin 10s linear infinite;
}

@keyframes loop-fade {
    0%   { opacity: 1; }
    50%  { opacity: 0.6; }
    100% { opacity: 1; }
}

$FadeLoop {
    animation: loop-fade 2s ease-in-out infinite;
}

$AutoMagic {
    opacity: 1;
    transition: var(--transition-opacity);

    @starting-style {
        opacity: 0;
    }
}

$AutoMagic$SlideLeft {
    transform: translate(0px, 0px);

    transition: var(--transition-opacity), var(--transition-transform);

    @starting-style {
        transform: var(--slide-left-initial);
    }
}

$AutoMagic$SlideUp {
    transform: translate(0px, 0px);

    transition: var(--transition-opacity), var(--transition-transform);

    @starting-style {
        transform: var(--slide-up-initial);
    }
}

$AutoMagic$Scale {
    transform: scale(1);
    transition: var(--transition-opacity), var(--transition-transform-bounce);

    @starting-style {
        transform: scale($InitialScale);
    }
}

/* shimmer */

$IsBusy {
    position: relative;
    overflow: hidden;
}

$IsBusy::before,
$IsBusy::after {
    content: "";
    position: absolute;
    inset: 0;
    background: linear-gradient(
            90deg,
            transparent 0%,
            rgba(255, 255, 255, 0.5) 50%,
            transparent 100%
    );
    animation: shimmer 1.5s infinite;
}

@keyframes shimmer {
    0%   { transform: translateX(-100%); }
    100% { transform: translateX(100%); }
}

/* utils */

$TransitionNameMatchElement { view-transition-name: match-element; }

$FadeIn {
    transition: var(--transition-opacity);

    @starting-style {
        opacity: 0;
    }
}

$FocusInSlow {
    transition: var(--transition-filter-slow), var(--transition-opacity-slow);

    @starting-style {
        filter: var(--magic-blur);
        opacity: 0;
    }
}

$FadeOut {
    transition: var(--transition-opacity);
    opacity: 0;

    @starting-style {
        opacity: 1;
    }
}

$ScaleOut {
    transition: var(--transition-transform);
    transform: scale($InitialScale);

    @starting-style {
        transform: scale(1);
    }
}

$ScaleIn {
    transition: var(--transition-transform-bounce);
    transform: scale(1);

    @starting-style {
        transform: scale($InitialScale);
    }
}

$ParticleRay {
    position: relative;
    overflow: hidden;
}
$ParticleRay::before,
$ParticleRay::after {
    content: "";
    position: absolute;
    top: 0;
    bottom: 0;
    left: 0;
    width: 100%;
    opacity: .8;
    z-index: -1;
    background: linear-gradient(to right, transparent, currentColor, transparent);
    animation: drift calc(4s + ${Css.RandomSeed.or(0)} * 1s) linear infinite;
    animation-delay: calc(2s + ${Css.RandomSeed.or(0)} * 1s);
    animation-fill-mode: backwards;
}
$ParticleRay::after { animation-duration: calc(2s + ${Css.RandomSeed.or(0)} * 1s); }
@keyframes drift {
    0%   { transform: translateX(-100%); }
    100% { transform: translateX(100%); }
}
"""
}