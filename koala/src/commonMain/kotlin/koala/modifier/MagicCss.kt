@file:Suppress("CssInvalidFunction")

package koala.modifier

import kotlinx.css.properties.IterationCount
import kotlinx.css.properties.Timing
import kotlinx.css.properties.cubicBezier
import kotlinx.css.properties.ms
import kotlinx.css.properties.s
import kotlinx.css.px

/** The timing and scale of Koala's transitions. */
object MagicStyle {
    const val Interval = 222
    const val InitialScale = .8

    val MagicInterval = Interval.ms
    val MagicIntervalLong = (Interval * 2).ms
    val MagicIntervalSlow = (Interval * 4).ms
    val MagicEasing = Timing.easeInOut
    val MagicCubicBounce = cubicBezier(0.34, 1.56, 0.64, 1.0)
    val MagicBlur = Blur(6.px)
    val SlideLeftInitial = Translate(20.px, 0.px)
    val SlideRightInitial = Translate((-20).px, 0.px)
    val SlideUpInitial = Translate(0.px, 20.px)
    val SlideDownInitial = Translate(0.px, (-20).px)

    /** The names of the keyframes the [Animation]s run. */
    object Keyframes {
        const val GlowShadow = "glow-shadow"
        const val AntiShadow = "anti-shadow"
        const val GlowBackground = "glow-background"
        const val HueSpin = "hueSpin"
    }

    object Animation {
        val GlowShadow = Animation(Keyframes.GlowShadow, 9.s, Timing.linear, IterationCount.infinite)
        val AntiShadow = Animation(Keyframes.AntiShadow, 9.s, Timing.linear, IterationCount.infinite)
        val GlowBackground = Animation(Keyframes.GlowBackground, 10.s, Timing.linear, IterationCount.infinite)
    }

    object Transition {
        val Opacity = Transition("opacity")
        val Transform = Transition("transform")
        val TransformBounce = Transition("transform", timing = MagicCubicBounce)
        val BorderRadius = Transition("border-radius")
        val Filter = Transition("filter")
        val BackgroundColor = Transition("background-color")
        val Height = Transition("height")
        val Width = Transition("width")
        val Color = Transition("color")
        val OutlineColor = Transition("outline-color")
        val BoxShadow = Transition("box-shadow")
        val Visibility = Transition("visibility")
        val Background = Transition("background")
        val OpacitySlow = Transition("opacity", MagicIntervalSlow)
        val FilterSlow = Transition("filter", MagicIntervalSlow)
    }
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

$GlowShadow {
    animation: ${MagicStyle.Animation.GlowShadow};
}

:root:not($DayTheme) $AntiShadow {
    animation: ${MagicStyle.Animation.AntiShadow};
}

$GlowBackground {
    animation: ${MagicStyle.Animation.GlowBackground};
}

@keyframes ${MagicStyle.Keyframes.AntiShadow} {
    0%   { filter: drop-shadow(0 3px 1px black); }
    25%  { filter: drop-shadow(0 3px 1px black); }
    40%  { filter: drop-shadow(-1px 3px 1px black); }
    65%  { filter: drop-shadow(0 3px 1px black); }
    80%  { filter: drop-shadow(1px 3px 2px black); }
    100% { filter: drop-shadow(0 3px 1px black); }
}

@keyframes ${MagicStyle.Keyframes.GlowShadow} {
    0%   { filter: drop-shadow(0 0 2px rgb(${KoalaVar.RhoRgb})); }
    25%  { filter: drop-shadow(0 -1px 3px rgb(${KoalaVar.BetaRgb})); }
    40%  { filter: drop-shadow(1px 0 1px rgb(${KoalaVar.RhoRgb})); }
    65%  { filter: drop-shadow(0 -1px 2px rgb(${KoalaVar.GammaRgb})); }
    80%  { filter: drop-shadow(-1px 0 1px rgb(${KoalaVar.BetaRgb})); }
    100% { filter: drop-shadow(0 0 2px rgb(${KoalaVar.RhoRgb})); }
}

@keyframes ${MagicStyle.Keyframes.GlowBackground} {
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
    transition: ${MagicStyle.Transition.Opacity};

    @starting-style {
        opacity: 0;
    }
}

$AutoMagic$SlideLeft {
    transform: translate(0px, 0px);

    transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Transform};

    @starting-style {
        transform: ${SlideLeftInitial};
    }
}

$AutoMagic$SlideUp {
    transform: translate(0px, 0px);

    transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.Transform};

    @starting-style {
        transform: ${SlideUpInitial};
    }
}

$AutoMagic$Scale {
    transform: scale(1);
    transition: ${MagicStyle.Transition.Opacity}, ${MagicStyle.Transition.TransformBounce};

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
    transition: ${MagicStyle.Transition.Opacity};

    @starting-style {
        opacity: 0;
    }
}

$FocusInSlow {
    transition: ${MagicStyle.Transition.FilterSlow}, ${MagicStyle.Transition.OpacitySlow};

    @starting-style {
        filter: ${MagicBlur};
        opacity: 0;
    }
}

$FadeOut {
    transition: ${MagicStyle.Transition.Opacity};
    opacity: 0;

    @starting-style {
        opacity: 1;
    }
}

$ScaleOut {
    transition: ${MagicStyle.Transition.Transform};
    transform: scale($InitialScale);

    @starting-style {
        transform: scale(1);
    }
}

$ScaleIn {
    transition: ${MagicStyle.Transition.TransformBounce};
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