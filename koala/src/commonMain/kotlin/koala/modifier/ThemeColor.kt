package koala.modifier

import kotlinx.css.Color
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
    val PaintLightness = ThemeVar("paint-lightness")
    val PaintChroma = ThemeVar("paint-chroma")
}

/** [color] at [alpha] opacity. */
fun Rgba(color: ThemeColor, alpha: Double = 1.0) = Color("rgba(var(--${color.name}), $alpha)")

/** [color] at the perceived [lightness] from 0 to 1, keeping its chroma and hue. */
fun Oklch(color: ThemeColor, lightness: Double) = Color("oklch(from rgb(var(--${color.name})) $lightness c h)")

/** [color] at the perceived lightness held in [lightness], keeping its chroma and hue. */
fun Oklch(color: ThemeColor, lightness: ThemeVar) = Color("oklch(from rgb(var(--${color.name})) ${lightness.color} c h)")

/** The color at the perceived [lightness], [chroma] and [hue] held in the theme or given. */
fun Oklch(lightness: ThemeVar, chroma: ThemeVar, hue: Double) = Color("oklch(${lightness.color} ${chroma.color} $hue)")

/** [color] mixed in sRGB with [other], [color] taking [percent] of the mix. */
fun ColorMix(color: Color, percent: Int, other: Color) = Color("color-mix(in srgb, $color $percent%, $other)")
