package koala.modifier

import kotlinx.css.Border
import kotlinx.css.Color
import kotlinx.css.Image
import kotlinx.css.LinearDimension
import kotlinx.css.Padding
import kotlinx.css.properties.BoxShadow
import kotlinx.css.properties.TextShadow

object KoalaVar {
    val Ink = Var<Rgb>("ink")
    val Paper = Var<Rgb>("paper")
    val White = Var<Rgb>("white")
    val Black = Var<Rgb>("black")
    val Gray = Var<Rgb>("gray")
    val Red = Var<Rgb>("red")
    val Green = Var<Rgb>("green")
    val Yellow = Var<Rgb>("yellow")
    val Purple = Var<Rgb>("purple")
    val SeaGreen = Var<Rgb>("sea-green")
    val Gold = Var<Rgb>("gold")
    val Cyan = Var<Rgb>("cyan")
    val Magenta = Var<Rgb>("magenta")

    val WhiteFg = Var<Color>("white-fg")
    val BlackBg = Var<Color>("black-bg")
    val InkFg = Var<Color>("ink-fg")
    val PaperBg = Var<Color>("paper-bg")
    val BodyBg = Var<Color>("body-bg")
    val CardBg = Var<Color>("card-bg")
    val InkBg = Var<Color>("ink-bg")
    val DialogBg = Var<Color>("dialog-bg")
    val ZenBg = Var<Color>("zen-bg")
    val TabsBg = Var<Color>("tabs-bg")
    val InkDim = Var<Color>("ink-dim")
    val InkDisabled = Var<Color>("ink-disabled")
    val GrayFg = Var<Color>("gray-fg")
    val RedFg = Var<Color>("red-fg")
    val DangerFg = Var<Color>("danger-fg")
    val ErrorFg = Var<Color>("error-fg")
    val GreenFg = Var<Color>("green-fg")
    val ValidFg = Var<Color>("valid-fg")
    val YellowFg = Var<Color>("yellow-fg")
    val CautionFg = Var<Color>("caution-fg")
    val SystemFg = Var<Color>("system-fg")
    val SeaGreenFg = Var<Color>("sea-green-fg")
    val GoldFg = Var<Color>("gold-fg")
    val LampFg = Var<Color>("lamp-fg")
    val CyanFg = Var<Color>("cyan-fg")
    val MagentaFg = Var<Color>("magenta-fg")

    val GrayBg = Var<Color>("gray-bg")
    val VoidBg = Var<Color>("void-bg")
    val DangerBg = Var<Color>("danger-bg")
    val ErrorBg = Var<Color>("error-bg")
    val ValidBg = Var<Color>("valid-bg")
    val SuccessBg = Var<Color>("success-bg")
    val RequiredBg = Var<Color>("required-bg")
    val SystemBg = Var<Color>("system-bg")
    val SeaGreenCardBg = Var<Color>("sea-green-card-bg")
    val GoldCardBg = Var<Color>("gold-card-bg")
    val LampBg = Var<Color>("lamp-bg")
    val CyanCardBg = Var<Color>("cyan-card-bg")
    val MagentaCardBg = Var<Color>("magenta-card-bg")
    val GoldGradientBg = Var<Image>("gold-gradient-bg")

    val OutlineLowFg = Var<Color>("outline-low-fg")
    val OutlineMidFg = Var<Color>("outline-mid-fg")
    val OutlineHighFg = Var<Color>("outline-high-fg")
    val OutlineLow = Var<Border>("outline-low")
    val OutlineMid = Var<Border>("outline-mid")
    val OutlineHigh = Var<Border>("outline-high")
    val VoidBorderColor = Var<Color>("void-border-color")

    val SkyLightness = Var<Number>("sky-lightness")
    val SkyChroma = Var<Number>("sky-chroma")

    val MoonShadow = Var<BoxShadow>("moon-shadow")
    val VignetteShadow = Var<BoxShadow>("vignette-shadow")
    val InputShadow = Var<BoxShadow>("input-shadow")
    val MoonShadowText = Var<TextShadow>("moon-shadow-text")
    val TextShadow = Var<TextShadow>("text-shadow")
    val BtnTextShadow = Var<TextShadow>("btn-text-shadow")
    val MoonDropShadow = Var<Filter>("moon-drop-shadow")

    val Unit = Var<LinearDimension>("unit")
    val CurveUnit = Var<LinearDimension>("curve-unit")
    val PrimaryButtonBg = Var<Color>("primary-button-bg")
    val AccentButtonBg = Var<Color>("accent-button-bg")
    val SecondaryButtonBg = Var<Color>("secondary-button-bg")
    val PrimaryButtonDayBg = Var<Color>("primary-button-day-bg")
    val AccentButtonDayBg = Var<Color>("accent-button-day-bg")
    val PrimaryFg = Var<Color>("primary-fg")
    val PrimaryLightFg = Var<Color>("primary-light-fg")
    val AccentFg = Var<Color>("accent-fg")
    val PrimaryCardBg = Var<Color>("primary-card-bg")
    val PrimaryGradientBg = Var<Image>("primary-gradient-bg")
    val AccentGradientBg = Var<Image>("accent-gradient-bg")

    val BtnOutline = Var<BoxShadow>("btn-outline")
    val BtnFontSize = Var<LinearDimension>("btn-font-size")
    val BtnFontWeight = Var<Number>("btn-font-weight")
    val BtnPadding = Var<Padding>("btn-padding")
    val BtnBorderRadius = Var<LinearDimension>("btn-border-radius")
    val ZenButtonDay = Var<Color>("zen-button-day")
    val AccentShadow = Var<BoxShadow>("accent-shadow")
    val PrimaryShadow = Var<BoxShadow>("primary-shadow")

    val Accent = Var<Rgb>("accent")
    val Primary = Var<Rgb>("primary")
    val ColorFlux = Var<String>("color-flux")
    val RhoColor = Var<String>("rho-color")
    val BetaColor = Var<String>("beta-color")
    val GammaColor = Var<String>("gamma-color")
    val RhoX = Var<LinearDimension>("rho-x")
    val BetaX = Var<LinearDimension>("beta-x")
    val GammaX = Var<LinearDimension>("gamma-x")
    val RhoY = Var<LinearDimension>("rho-y")
    val BetaY = Var<LinearDimension>("beta-y")
    val GammaY = Var<LinearDimension>("gamma-y")
    val RhoRadius = Var<Int>("rho-radius")
    val BetaRadius = Var<Int>("beta-radius")
    val GammaRadius = Var<Int>("gamma-radius")
    val RhoFocus = Var<LinearDimension>("rho-focus")
    val BetaFocus = Var<LinearDimension>("beta-focus")
    val GammaFocus = Var<LinearDimension>("gamma-focus")
    val RhoShineX = Var<LinearDimension>("rho-shine-x")
    val BetaShineX = Var<LinearDimension>("beta-shine-x")
    val GammaShineX = Var<LinearDimension>("gamma-shine-x")
    val RhoShineY = Var<LinearDimension>("rho-shine-y")
    val BetaShineY = Var<LinearDimension>("beta-shine-y")
    val GammaShineY = Var<LinearDimension>("gamma-shine-y")
    val Curve = Var<kotlin.Float>("curve")

    /** The vars a page's [KoalaTheme] sets inline on `body`. */
    val PageThemeVars = listOf(
        Accent, Primary, ColorFlux,
        RhoColor, BetaColor, GammaColor,
        RhoX, BetaX, GammaX,
        RhoY, BetaY, GammaY,
        RhoRadius, BetaRadius, GammaRadius,
        RhoFocus, BetaFocus, GammaFocus,
        RhoShineX, BetaShineX, GammaShineX,
        RhoShineY, BetaShineY, GammaShineY,
        Curve,
    )
}
