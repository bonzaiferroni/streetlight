package koala.modifier

import kotlinx.css.Color
import kotlinx.css.CssBuilder
import kotlinx.css.LinearDimension
import kotlinx.css.properties.BoxShadow
import kotlinx.css.properties.BoxShadowInset
import kotlinx.css.pct
import kotlinx.css.properties.IterationCount
import kotlinx.css.properties.Timing
import kotlinx.css.properties.s
import kotlinx.css.px
import kotlinx.css.rem

val RootCss get() = KoalaVar.setKoalaVars(Koala).toString()

private fun KoalaVar.setKoalaVars(theme: KoalaTheme) = CssBuilder().apply {
    root {
        setRootSpacing(theme)
        setRootRgbs(theme)
        setRootForegrounds()
        setRootBackgrounds()
        setRootOutlines()
        setRootSky()
        setRootGlows(theme)
        setRootAnimations()
        setRootShadows()
    }
    rule("body") {
        setBodyThemeVars()
        setBodyButtonVars()
    }
    rule(":root$DayTheme") {
        setDayVars(theme)
    }
}

context(css: CssBuilder)
private fun KoalaVar.setDayVars(theme: KoalaTheme) {
    // paper a step deeper and warmer than the body, which keeps the light ink, so surfaces drawn from paper stand out
    Paper.set(theme.ink.mix(theme.gold, .1f))
    BodyBg.set(Color("rgb(${theme.ink})"))
    Ink.set(theme.paper * 2)
    SkyLightness.set(.82)
    SkyFg.set(Rgba(Gold, .45))
}

context(css: CssBuilder)
private fun KoalaVar.setRootSpacing(theme: KoalaTheme) {
    Unit.set(theme.spacingUnit)
}

context(css: CssBuilder)
private fun KoalaVar.setRootRgbs(theme: KoalaTheme) {
    Paper.set(theme.paper)
    Ink.set(theme.ink)
    White.set(theme.ink)
    Black.set(theme.paper)
    Gray.set(theme.gray)
    Red.set(theme.red)
    Green.set(theme.green)
    Yellow.set(theme.yellow)
    Purple.set(theme.purple)
    SeaGreen.set(theme.seaGreen)
    Gold.set(theme.gold)
    Cyan.set(theme.cyan)
    Magenta.set(theme.magenta)
    Primary.set(theme.primary)
    Accent.set(theme.accent)
}

context(css: CssBuilder)
private fun KoalaVar.setRootForegrounds() {
    val ink = Rgb(Ink)

    WhiteFg.set(Rgb(White))
    InkFg.set(ink)
    ColorScheme.set(InkFg)
    InkDim.set(Rgba(Ink, .8))
    InkDisabled.set(ColorMix(InkFg, 50, PaperBg))
    OutlineLowFg.set(Rgba(Ink, .1))
    OutlineMidFg.set(Rgba(Ink, .2))
    OutlineHighFg.set(Rgba(Ink, .5))
    GrayFg.set(Rgb(Gray))
    RedFg.set(ColorMix(Rgb(Red), 75, ink))
    ErrorFg.set(ColorMix(Rgb(Red), 75, ink))
    GreenFg.set(ColorMix(Rgb(Green), 25, ink))
    ValidFg.set(ColorMix(Rgb(Green), 75, Rgb(Ink)))
    YellowFg.set(ColorMix(Rgb(Yellow), 25, Rgb(Ink)))
    CautionFg.set(ColorMix(Rgb(Yellow), 75, Rgb(Ink)))
    SystemFg.set(ColorMix(Rgb(Purple), 50, Rgb(Ink)))
    SeaGreenFg.set(ColorMix(Rgb(SeaGreen), 50, Rgb(Ink)))
    GoldFg.set(ColorMix(Rgb(Gold), 75, Rgb(Ink)))
    LampFg.set(ColorMix(Rgb(Gold), 75, Rgb(Ink)))
    CyanFg.set(ColorMix(Rgb(Cyan), 75, Rgb(Ink)))
    MagentaFg.set(ColorMix(Rgb(Magenta), 75, Rgb(Ink)))
}

context(css: CssBuilder)
private fun KoalaVar.setRootBackgrounds() {
    PaperBg.set(Rgb(Paper))
    BodyBg.set(PaperBg)
    CardBg.set(Rgba(Paper, .4))
    InkBg.set(Rgba(Ink, .05))
    DialogBg.set(Rgba(Paper, .8))
    ZenBg.set(Rgba(Paper, .25))
    GrayBg.set(ColorMix(GrayFg, 50, PaperBg))
    SecondaryButtonBg.set(GrayBg)
    VoidBg.set(ColorMix(PaperBg, 89, InkFg))
    DangerBg.set(ColorMix(Rgb(Red), 75, Rgb(Paper)))
    ErrorBg.set(ColorMix(Rgb(Red), 25, Rgb(Paper)))
    ValidBg.set(ColorMix(Rgb(Green), 33, Rgb(Paper)))
    SuccessBg.set(ColorMix(Rgb(Green), 25, Rgb(Paper)))
    RequiredBg.set(ColorMix(Rgb(Yellow), 33, Rgb(Paper)))
    SystemBg.set(ColorMix(Rgb(Purple), 50, VoidBg.color))
    SeaGreenCardBg.set(ColorMix(Rgba(SeaGreen, .2), 50, CardBg.color))
    GoldCardBg.set(ColorMix(Rgba(Gold, .2), 50, CardBg.color))
    CyanCardBg.set(ColorMix(Rgba(Cyan, .2), 50, CardBg.color))
    MagentaCardBg.set(ColorMix(Rgba(Magenta, .2), 50, CardBg.color))
    GoldGradientBg.set(cardGradientBg(GoldFg))
}

context(css: CssBuilder)
private fun KoalaVar.setRootOutlines() {
    OutlineLow.set(Border(2.px, OutlineLowFg))
    OutlineMid.set(Border(2.px, OutlineMidFg))
    OutlineHigh.set(Border(2.px, OutlineHighFg))
    VoidBorderColor.set(ColorMix(VoidBg, 90, InkFg))
}

context(css: CssBuilder)
private fun KoalaVar.setRootSky() {
    SkyLightness.set(.48)
    SkyChroma.set(.07)
    SkyFg.set(Rgba(Ink, .15))
}

context(css: CssBuilder)
private fun KoalaVar.setRootGlows(theme: KoalaTheme) = with(theme) {
    RhoRgb.set(rho.color)
    BetaRgb.set(beta.color)
    GammaRgb.set(gamma.color)
    RhoColor.set(rho.rgba())
    BetaColor.set(beta.rgba())
    GammaColor.set(gamma.rgba())
    RhoX.set(rho.position.x.pct)
    BetaX.set(beta.position.x.pct)
    GammaX.set(gamma.position.x.pct)
    RhoY.set(rho.position.y.pct)
    BetaY.set(beta.position.y.pct)
    GammaY.set(gamma.position.y.pct)
    RhoRadius.set(rho.position.radius)
    BetaRadius.set(beta.position.radius)
    GammaRadius.set(gamma.position.radius)
    RhoFocus.set(rho.focus.pct)
    BetaFocus.set(beta.focus.pct)
    GammaFocus.set(gamma.focus.pct)
    RhoShineX.set(rho.position.shineAnchor().first.pct)
    BetaShineX.set(beta.position.shineAnchor().first.pct)
    GammaShineX.set(gamma.position.shineAnchor().first.pct)
    RhoShineY.set(rho.position.shineAnchor().second.pct)
    BetaShineY.set(beta.position.shineAnchor().second.pct)
    GammaShineY.set(gamma.position.shineAnchor().second.pct)
}

context(css: CssBuilder)
private fun KoalaVar.setRootAnimations() {
    ColorFlux.set(Animation(MagicStyle.Keyframes.HueSpin, 30.s, Timing.linear, IterationCount.infinite))
}

context(css: CssBuilder)
private fun KoalaVar.setRootShadows() {
    MoonShadow.set(BoxShadow(.05, 4.px), BoxShadow(.05, 12.px))
    // a glow of ink at night and a shadow by day, its blurs evenly spaced, without spread, so it falls off with no edge
    InkShadow.set(
        BoxShadow(Rgba(Ink, .03), 0.px, 0.px, 16.px),
        BoxShadow(Rgba(Ink, .03), 0.px, 0.px, 32.px),
        BoxShadow(Rgba(Ink, .03), 0.px, 0.px, 48.px),
    )
    VignetteShadow.set(BoxShadowInset(Black(.4), blurRadius = 100.px))
    InputShadow.set(BoxShadow(Black(.4), offsetY = 1.px, blurRadius = 2.px), BoxShadow(Black(.3), blurRadius = 6.px))
    MoonShadowText.set(TextShadow(PaperBg.color, 2.px, 4.px), TextShadow(PaperBg.color, 2.px, 8.px))
    TextShadow.set(TextShadow(PaperBg.color, 1.px, 2.px), TextShadow(PaperBg.color, 0.px, 4.px))
    MoonDropShadow.set(DropShadow(PaperBg.color, 4.px, 4.px))
}

context(css: CssBuilder)
private fun KoalaVar.setBodyThemeVars() {
    // set on body, where pages set Curve, so it reads the page's curve
    CurveUnit.set(LinearDimension("calc($Unit * $Curve)"))

    PrimaryButtonBg.set(buttonBg(Primary))
    PrimaryFg.set(ColorMix(Rgb(Primary), 50, Rgb(Ink)))
    PrimaryLightFg.set(ColorMix(Rgb(Primary), 25, Rgb(Ink)))
    PrimaryGradientBg.set(cardGradientBg(PrimaryFg))
    PrimaryButtonDayBg.set(ColorMix(PrimaryButtonBg.color, 80, Color.black))
    PrimaryCardBg.set(ColorMix(Rgba(Primary, .2), 50, CardBg.color))

    AccentButtonBg.set(buttonBg(Accent))
    AccentFg.set(ColorMix(Rgb(Accent), 50, Rgb(Ink)))
    AccentGradientBg.set(cardGradientBg(AccentFg))
    AccentButtonDayBg.set(ColorMix(AccentButtonBg.color, 80, Color.black))

    GoldButtonBg.set(buttonBg(Gold))
}

context(css: CssBuilder)
private fun KoalaVar.setBodyButtonVars() {
    ZenButtonDay.set(Rgba(Paper, .5))
    AccentShadow.set(BoxShadow(AccentButtonBg.color, blurRadius = .8.rem), ButtonStyle.BtnOutline)
    GoldShadow.set(BoxShadow(GoldButtonBg.color, blurRadius = .8.rem), ButtonStyle.BtnOutline)
    PrimaryShadow.set(BoxShadow(PrimaryButtonBg.color, blurRadius = .8.rem), ButtonStyle.BtnOutline)
}
