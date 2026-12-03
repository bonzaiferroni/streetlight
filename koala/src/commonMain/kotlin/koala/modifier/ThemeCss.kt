@file:Suppress("CssInvalidPseudoSelector", "CssInvalidHtmlTagReference", "CssInvalidPropertyValue")

package koala.modifier

import kotlinx.css.Color
import kotlinx.css.LinearDimension

// language="CSS"
val ThemeCss get() = with(Koala) { """
@property --rho-color { syntax: '<color>'; inherits: true; initial-value: ${rho.rgba()}; }
@property --beta-color { syntax: '<color>'; inherits: true; initial-value: ${beta.rgba()}; }
@property --gamma-color { syntax: '<color>'; inherits: true; initial-value: ${gamma.rgba()}; }
@property --rho-x { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.x}%; }
@property --beta-x { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.x}%; }
@property --gamma-x { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.x}%; }
@property --rho-y { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.y}%; }
@property --beta-y { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.y}%; }
@property --gamma-y { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.y}%; }
@property --rho-radius { syntax: '<number>'; inherits: true; initial-value: ${rho.position.radius}; }
@property --beta-radius { syntax: '<number>'; inherits: true; initial-value: ${beta.position.radius}; }
@property --gamma-radius { syntax: '<number>'; inherits: true; initial-value: ${gamma.position.radius}; }
@property --rho-focus { syntax: '<percentage>'; inherits: true; initial-value: ${rho.focus}%; }
@property --beta-focus { syntax: '<percentage>'; inherits: true; initial-value: ${beta.focus}%; }
@property --gamma-focus { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.focus}%; }
@property --rho-shine-x { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.shineAnchor().first}%; }
@property --beta-shine-x { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.shineAnchor().first}%; }
@property --gamma-shine-x { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.shineAnchor().first}%; }
@property --rho-shine-y { syntax: '<percentage>'; inherits: true; initial-value: ${rho.position.shineAnchor().second}%; }
@property --beta-shine-y { syntax: '<percentage>'; inherits: true; initial-value: ${beta.position.shineAnchor().second}%; }
@property --gamma-shine-y { syntax: '<percentage>'; inherits: true; initial-value: ${gamma.position.shineAnchor().second}%; }
@property --curve { syntax: '<number>'; inherits: true; initial-value: 1; }

:root {
    scrollbar-color: ${KoalaVar.InkFg} ${KoalaVar.VoidBg};
    scrollbar-width: thin;
}

body {
    background-color: ${KoalaVar.BodyBg};
    transition: --curve ${KoalaTheme.ThemeTransitionSeconds}s ${MagicStyle.MagicCubicBounce},
        ${MagicStyle.Transition.BackgroundColor}, ${MagicStyle.Transition.Color};
}

body::before {
    content: "";
    position: fixed;
    inset: 0;
    pointer-events: none;
    z-index: ${AppLayer.Backdrop.zIndex};
    background:
        ${glowGradient(KoalaVar.RhoColor, KoalaVar.RhoX, KoalaVar.RhoY, KoalaVar.RhoRadius, KoalaVar.RhoFocus)},
        ${glowGradient(KoalaVar.BetaColor, KoalaVar.BetaX, KoalaVar.BetaY, KoalaVar.BetaRadius, KoalaVar.BetaFocus)},
        ${glowGradient(KoalaVar.GammaColor, KoalaVar.GammaX, KoalaVar.GammaY, KoalaVar.GammaRadius, KoalaVar.GammaFocus)};
    animation: ${KoalaVar.ColorFlux};
    will-change: filter;
    filter: hue-rotate(0deg);

    transition-property:
        --accent, --primary,
        --rho-color, --rho-x, --rho-y, --rho-radius, --rho-focus,
        --beta-color, --beta-x, --beta-y, --beta-radius, --beta-focus,
        --gamma-color, --gamma-x, --gamma-y, --gamma-radius, --gamma-focus;
    transition-duration: ${KoalaTheme.ThemeTransitionSeconds}s;
    transition-timing-function: ${MagicStyle.MagicCubicBounce};
}
""" }

/** The radial gradient of one background glow, of [color] centered at [x] and [y], its [radius] a percentage of the
 * viewport's diagonal, solid out to [focus] and fading beyond. */
private fun glowGradient(
    color: Var<Color>,
    x: Var<LinearDimension>,
    y: Var<LinearDimension>,
    radius: Var<Number>,
    focus: Var<LinearDimension>,
) = """radial-gradient(circle calc(hypot(100vw, 100vh) * $radius / 100) at $x $y,
        $color $focus,
        color-mix(in oklab, $color, transparent 45%) calc($focus + (100% - $focus) * 0.30),
        color-mix(in oklab, $color, transparent 72%) calc($focus + (100% - $focus) * 0.55),
        color-mix(in oklab, $color, transparent 88%) calc($focus + (100% - $focus) * 0.75),
        color-mix(in oklab, $color, transparent 96%) calc($focus + (100% - $focus) * 0.90),
        transparent 100%)"""
