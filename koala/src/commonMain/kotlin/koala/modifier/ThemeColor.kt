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

/** [color] at [alpha] opacity. */
fun Rgba(color: ThemeColor, alpha: Double = 1.0) = Color("rgba(var(--${color.name}), $alpha)")
