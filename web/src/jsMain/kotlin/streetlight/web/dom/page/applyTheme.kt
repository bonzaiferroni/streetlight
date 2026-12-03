package streetlight.web.dom.page

import koala.modifier.KoalaVar
import koala.modifier.rgba
import koala.modifier.removeStyle
import koala.modifier.setStyle
import koala.modifier.shineAnchor
import kotlinx.css.Color
import kotlinx.css.pct
import streetlight.model.data.PageBackgroundMode
import streetlight.model.data.PageTheme
import web.dom.document
import koala.modifier.AnimationValue

/** Sets [theme] on the body, or clears the page theme when `null`. */
fun applyTheme(theme: PageTheme?) {
    val body = document.body
    val lightless = theme?.backgroundMode == PageBackgroundMode.None
    body.setStyle(KoalaVar.Accent, theme?.accent)
    body.setStyle(KoalaVar.Primary, theme?.primary)
    body.setStyle(KoalaVar.RhoColor, theme?.rho?.rgba())
    body.setStyle(KoalaVar.BetaColor, theme?.beta?.rgba())
    body.setStyle(KoalaVar.GammaColor, theme?.gamma?.rgba())
    body.setStyle(KoalaVar.RhoX, theme?.rho?.position?.x?.pct)
    body.setStyle(KoalaVar.BetaX, theme?.beta?.position?.x?.pct)
    body.setStyle(KoalaVar.GammaX, theme?.gamma?.position?.x?.pct)
    body.setStyle(KoalaVar.RhoY, theme?.rho?.position?.y?.pct)
    body.setStyle(KoalaVar.BetaY, theme?.beta?.position?.y?.pct)
    body.setStyle(KoalaVar.GammaY, theme?.gamma?.position?.y?.pct)
    body.setStyle(KoalaVar.RhoRadius, if (lightless) 0 else theme?.rho?.position?.radius)
    body.setStyle(KoalaVar.BetaRadius, if (lightless) 0 else theme?.beta?.position?.radius)
    body.setStyle(KoalaVar.GammaRadius, if (lightless) 0 else theme?.gamma?.position?.radius)
    body.setStyle(KoalaVar.RhoFocus, theme?.rho?.focus?.pct)
    body.setStyle(KoalaVar.BetaFocus, theme?.beta?.focus?.pct)
    body.setStyle(KoalaVar.GammaFocus, theme?.gamma?.focus?.pct)
    body.setStyle(KoalaVar.RhoShineX, theme?.rho?.position?.shineAnchor()?.first?.pct)
    body.setStyle(KoalaVar.BetaShineX, theme?.beta?.position?.shineAnchor()?.first?.pct)
    body.setStyle(KoalaVar.GammaShineX, theme?.gamma?.position?.shineAnchor()?.first?.pct)
    body.setStyle(KoalaVar.RhoShineY, theme?.rho?.position?.shineAnchor()?.second?.pct)
    body.setStyle(KoalaVar.BetaShineY, theme?.beta?.position?.shineAnchor()?.second?.pct)
    body.setStyle(KoalaVar.GammaShineY, theme?.gamma?.position?.shineAnchor()?.second?.pct)
    body.setStyle(KoalaVar.Curve, theme?.curve)

    when (theme?.backgroundMode) {
        null, PageBackgroundMode.Flux -> body.removeStyle(KoalaVar.ColorFlux)
        else -> body.setStyle(KoalaVar.ColorFlux.of(AnimationValue.none))
    }
}

/**
 * Turns the page's lights down to nothing, leaving the rest of its theme as it is, until [applyTheme] next sets or
 * clears the page theme.
 */
fun dimLights() {
    val body = document.body
    body.setStyle(KoalaVar.RhoColor, LIGHTLESS)
    body.setStyle(KoalaVar.BetaColor, LIGHTLESS)
    body.setStyle(KoalaVar.GammaColor, LIGHTLESS)
}

private val LIGHTLESS = Color.transparent
