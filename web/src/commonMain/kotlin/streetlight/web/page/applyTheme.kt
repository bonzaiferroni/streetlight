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
    if (backgroundMode != PageBackgroundMode.Flux) KoalaVar.ColorFlux.of("none") else null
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

// fun applyTheme(theme: PageTheme?) {
//    val body = document.body ?: return
//    body.setStyle(KoalaVar.Accent, theme?.accent)
//    body.setStyle(KoalaVar.Primary, theme?.primary)
//    body.setStyle(KoalaVar.RhoColor, theme?.rho?.rgba())
//    body.setStyle(KoalaVar.BetaColor, theme?.beta?.rgba())
//    body.setStyle(KoalaVar.GammaColor, theme?.gamma?.rgba())
//    body.setStyle(KoalaVar.RhoX, theme?.rho?.position?.x?.pct)
//    body.setStyle(KoalaVar.BetaX, theme?.beta?.position?.x?.pct)
//    body.setStyle(KoalaVar.GammaX, theme?.gamma?.position?.x?.pct)
//    body.setStyle(KoalaVar.RhoY, theme?.rho?.position?.y?.pct)
//    body.setStyle(KoalaVar.BetaY, theme?.beta?.position?.y?.pct)
//    body.setStyle(KoalaVar.GammaY, theme?.gamma?.position?.y?.pct)
//    body.setStyle(KoalaVar.RhoRadius, theme?.rho?.position?.radius)
//    body.setStyle(KoalaVar.BetaRadius, theme?.beta?.position?.radius)
//    body.setStyle(KoalaVar.GammaRadius, theme?.gamma?.position?.radius)
//    body.setStyle(KoalaVar.RhoFocus, theme?.rho?.focus?.pct)
//    body.setStyle(KoalaVar.BetaFocus, theme?.beta?.focus?.pct)
//    body.setStyle(KoalaVar.GammaFocus, theme?.gamma?.focus?.pct)
//
//    when (theme?.colorFlux) {
//        false -> body.setStyle(KoalaVar.ColorFlux.to("none"))
//        else -> body.removeStyle(KoalaVar.ColorFlux)
//    }
//}