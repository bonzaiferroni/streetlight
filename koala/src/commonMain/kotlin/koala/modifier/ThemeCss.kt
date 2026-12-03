@file:Suppress("CssInvalidPseudoSelector", "CssInvalidHtmlTagReference", "CssInvalidPropertyValue")

package koala.modifier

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
    radial-gradient(circle calc(hypot(100vw, 100vh) * ${KoalaVar.RhoRadius} / 100) at ${KoalaVar.RhoX} ${KoalaVar.RhoY},
        ${KoalaVar.RhoColor} ${KoalaVar.RhoFocus},
        color-mix(in oklab, ${KoalaVar.RhoColor}, transparent 45%) calc(${KoalaVar.RhoFocus} + (100% - ${KoalaVar.RhoFocus}) * 0.30),
        color-mix(in oklab, ${KoalaVar.RhoColor}, transparent 72%) calc(${KoalaVar.RhoFocus} + (100% - ${KoalaVar.RhoFocus}) * 0.55),
        color-mix(in oklab, ${KoalaVar.RhoColor}, transparent 88%) calc(${KoalaVar.RhoFocus} + (100% - ${KoalaVar.RhoFocus}) * 0.75),
        color-mix(in oklab, ${KoalaVar.RhoColor}, transparent 96%) calc(${KoalaVar.RhoFocus} + (100% - ${KoalaVar.RhoFocus}) * 0.90),
        transparent 100%),
    radial-gradient(circle calc(hypot(100vw, 100vh) * ${KoalaVar.BetaRadius} / 100) at ${KoalaVar.BetaX} ${KoalaVar.BetaY},
        ${KoalaVar.BetaColor} ${KoalaVar.BetaFocus},
        color-mix(in oklab, ${KoalaVar.BetaColor}, transparent 45%) calc(${KoalaVar.BetaFocus} + (100% - ${KoalaVar.BetaFocus}) * 0.30),
        color-mix(in oklab, ${KoalaVar.BetaColor}, transparent 72%) calc(${KoalaVar.BetaFocus} + (100% - ${KoalaVar.BetaFocus}) * 0.55),
        color-mix(in oklab, ${KoalaVar.BetaColor}, transparent 88%) calc(${KoalaVar.BetaFocus} + (100% - ${KoalaVar.BetaFocus}) * 0.75),
        color-mix(in oklab, ${KoalaVar.BetaColor}, transparent 96%) calc(${KoalaVar.BetaFocus} + (100% - ${KoalaVar.BetaFocus}) * 0.90),
        transparent 100%),
    radial-gradient(circle calc(hypot(100vw, 100vh) * ${KoalaVar.GammaRadius} / 100) at ${KoalaVar.GammaX} ${KoalaVar.GammaY},
        ${KoalaVar.GammaColor} ${KoalaVar.GammaFocus},
        color-mix(in oklab, ${KoalaVar.GammaColor}, transparent 45%) calc(${KoalaVar.GammaFocus} + (100% - ${KoalaVar.GammaFocus}) * 0.30),
        color-mix(in oklab, ${KoalaVar.GammaColor}, transparent 72%) calc(${KoalaVar.GammaFocus} + (100% - ${KoalaVar.GammaFocus}) * 0.55),
        color-mix(in oklab, ${KoalaVar.GammaColor}, transparent 88%) calc(${KoalaVar.GammaFocus} + (100% - ${KoalaVar.GammaFocus}) * 0.75),
        color-mix(in oklab, ${KoalaVar.GammaColor}, transparent 96%) calc(${KoalaVar.GammaFocus} + (100% - ${KoalaVar.GammaFocus}) * 0.90),
        transparent 100%);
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