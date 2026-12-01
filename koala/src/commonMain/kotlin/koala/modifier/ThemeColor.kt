package koala.modifier

import kotlinx.css.Color
import kotlinx.css.LinearDimension
import kotlin.jvm.JvmInline

/** A theme color held in the custom property `--[name]` as the channels of an RGB triplet, given an opacity by [Rgba]. */
@JvmInline
value class ThemeColor(val name: String)

/** The theme colors held as RGB triplets. */
object ThemeColors {
    val Magenta = ThemeColor("magenta")
    val Cyan = ThemeColor("cyan")
    val Gold = ThemeColor("gold")
    val SeaGreen = ThemeColor("sea-green")
}

/** A theme color held whole in the custom property `--[name]`, read as a [color]. */
@JvmInline
value class ThemeVar(val name: String) {
    val color get() = Color("var(--$name)")
}

/** The theme colors held whole. */
object ThemeVars {
    val CardBg = ThemeVar("card-bg")
}

/** [color] at [alpha] opacity. */
fun Rgba(color: ThemeColor, alpha: Double = 1.0) = Color("rgba(var(--${color.name}), $alpha)")

/** [color] mixed in sRGB with [other], [color] taking [share] of the mix. */
fun ColorMix(color: Color, share: LinearDimension, other: Color) = Color("color-mix(in srgb, $color $share, $other)")
