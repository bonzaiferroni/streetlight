@file:Suppress("CssInvalidPseudoSelector")

package streetlight.web.page

import koala.modifier.Class
import koala.modifier.Glow
import koala.modifier.KoalaVar
import koala.modifier.rgba
import koala.modifier.setStyle
import koala.modifier.shineAnchor
import koala.modifier.styleOf
import kotlinx.css.pct
import kotlinx.html.BODY
import streetlight.model.data.PageBackgroundMode
import streetlight.model.data.PageTheme
import koala.modifier.AnimationValue

/** Sets the colors and gradients of [theme] as the body's custom properties. */
fun BODY.applyTheme(theme: PageTheme) = setStyle(theme.toStyleSet())

/** The custom properties that set the colors and gradients of this theme. */
fun PageTheme.toStyleSet() = styleOf(
    KoalaVar.Accent.of(accent),
    KoalaVar.Primary.of(primary),
    KoalaVar.RhoColor.of(rho.rgba()),
    KoalaVar.BetaColor.of(beta.rgba()),
    KoalaVar.GammaColor.of(gamma.rgba()),
    KoalaVar.RhoX.of(rho.position.x.pct),
    KoalaVar.BetaX.of(beta.position.x.pct),
    KoalaVar.GammaX.of(gamma.position.x.pct),
    KoalaVar.RhoY.of(rho.position.y.pct),
    KoalaVar.BetaY.of(beta.position.y.pct),
    KoalaVar.GammaY.of(gamma.position.y.pct),
    KoalaVar.RhoRadius.of(lightRadius(rho)),
    KoalaVar.BetaRadius.of(lightRadius(beta)),
    KoalaVar.GammaRadius.of(lightRadius(gamma)),
    KoalaVar.RhoFocus.of(rho.focus.pct),
    KoalaVar.BetaFocus.of(beta.focus.pct),
    KoalaVar.GammaFocus.of(gamma.focus.pct),
    KoalaVar.RhoShineX.of(rho.position.shineAnchor().first.pct),
    KoalaVar.BetaShineX.of(beta.position.shineAnchor().first.pct),
    KoalaVar.GammaShineX.of(gamma.position.shineAnchor().first.pct),
    KoalaVar.RhoShineY.of(rho.position.shineAnchor().second.pct),
    KoalaVar.BetaShineY.of(beta.position.shineAnchor().second.pct),
    KoalaVar.GammaShineY.of(gamma.position.shineAnchor().second.pct),
    KoalaVar.Curve.of(curve),
    if (backgroundMode != PageBackgroundMode.Flux) KoalaVar.ColorFlux.of(AnimationValue.none) else null
)

/** The radius of [glow], or 0 when the page shows no lights. */
private fun PageTheme.lightRadius(glow: Glow) =
    if (backgroundMode == PageBackgroundMode.None) 0 else glow.position.radius

/** The `localStorage` key of the viewer's default theme, held as the root's inline style. */
const val DEFAULT_THEME_KEY = "streetlight.default-theme-style"

/** A root modifier that keeps pages on the viewer's default theme, ignoring their own. */
val DefaultThemeOnly = Class("default-theme-only")

// language="CSS"
val PageThemeCss get() = """
/* the body inherits the default theme from the root, over a page theme's inline style */
:root$DefaultThemeOnly body {
${KoalaVar.PageThemeVars.joinToString("\n") { "    ${it.identifier}: inherit !important;" }}
}
"""
