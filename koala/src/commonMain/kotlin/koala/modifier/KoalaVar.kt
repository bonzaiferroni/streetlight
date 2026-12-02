package koala.modifier

import kotlinx.css.Color

object KoalaVar {
    val Ink = RgbVar("ink")
    val Paper = RgbVar("paper")
    val White = RgbVar("white")
    val Black = RgbVar("black")

    val WhiteFg = ColorVar("white-fg")
    val BlackBg = ColorVar("black-bg")
    val InkFg = ColorVar("ink-fg")
    val PaperBg = ColorVar("paper-bg")
    val BodyBg = ColorVar("body-bg")
    val CardBg = ColorVar("card-bg")
    val InkBg = ColorVar("ink-bg")
    val DialogBg = ColorVar("dialog-bg")
    val ZenBg = ColorVar("zen-bg")
    val TabsBg = ColorVar("tabs-bg")
    val InkDim = ColorVar("ink-dim")
    val InkDisabled = ColorVar("ink-disabled")

    val SkyLightness = NumberVar("sky-lightness")
    val SkyChroma = NumberVar("sky-chroma")
}

/** The theme colors held as RGB triplets. */
object ThemeColors {
    val Magenta = ColorVar("magenta")
    val Cyan = ColorVar("cyan")
    val Gold = ColorVar("gold")
    val SeaGreen = ColorVar("sea-green")
}
