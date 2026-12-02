@file:Suppress("FunctionName")

package koala.modifier

import kotlinx.css.Border
import kotlinx.css.BorderStyle
import kotlinx.css.Color
import kotlinx.css.CssValue
import kotlinx.css.LinearDimension
import kotlinx.css.properties.BoxShadow
import kotlinx.css.properties.BoxShadowInset
import kotlinx.css.properties.TextShadow
import kotlinx.css.px

/** [rgb] at [alpha] opacity. */
fun Rgba(rgb: Property<Rgb>, alpha: Number) = Color("rgba($rgb, $alpha)")

fun Rgb(rgb: Property<Rgb>) = Color("rgb($rgb)")

fun Black(opacity: Number) = Color("rgba(0, 0, 0, $opacity)")

/** [color] at the perceived [lightness] from 0 to 1, keeping its chroma and hue. */
fun Oklch(color: Property<Rgb>, lightness: Double) = Color("oklch(from rgb($color) $lightness c h)")

/** [color] at the perceived lightness held in [lightness], keeping its chroma and hue. */
fun Oklch(color: Property<Rgb>, lightness: Property<Number>) = Color("oklch(from rgb($color) $lightness c h)")

/** The color at the perceived [lightness], [chroma] and [hue] held in the theme or given. */
fun Oklch(lightness: Property<Number>, chroma: Property<Number>, hue: Number) = Color("oklch($lightness $chroma $hue)")

fun Oklch(lightness: Number, chroma: Number, hue: Number, opacity: Number) = Color("oklch($lightness $chroma $hue / $opacity)")

/** [color] mixed in sRGB with [other], [color] taking [percent] of the mix. */
fun ColorMix(color: Color, percent: Int, other: Color) = Color("color-mix(in srgb, $color $percent%, $other)")

fun ColorMix(color: Property<Color>, percent: Int, other: Property<Color>) = Color("color-mix(in srgb, $color $percent%, $other)")

fun Border(width: LinearDimension, color: Property<Color>) = Border(width, BorderStyle.solid, color.color)

fun BoxShadow(opacity: Number, radius: LinearDimension) =
    BoxShadow(Black(opacity), 0.px, 0.px, radius, radius)

fun BoxShadowInset(opacity: Number, radius: LinearDimension) =
    BoxShadowInset(Black(opacity), 0.px, 0.px, radius, radius)

/** A text shadow of [color], dropped [offsetY] and blurred by [blur]. */
fun TextShadow(color: Color, offsetY: LinearDimension, blur: LinearDimension): TextShadow =
    object : TextShadow(color) {
        override val value = "0 $offsetY $blur $color"
    }

/** A `drop-shadow()` filter of [color], dropped [offsetY] and blurred by [blur]. */
fun DropShadow(color: Color, offsetY: LinearDimension, blur: LinearDimension) =
    Filter("drop-shadow(0 $offsetY $blur $color)")

/** A value of the `filter` property. */
class Filter(value: String) : CssValue(value)

/** The custom property [this] read as a [Color]. */
val Property<Color>.color get() = Color(toString())

/** The custom property [this] read as a [LinearDimension]. */
val Property<LinearDimension>.length get() = LinearDimension(toString())

/** The custom property [this] read as a [BoxShadow], to place among other shadows. */
val Property<BoxShadow>.shadow: BoxShadow get() = object : BoxShadow() {
    override val value = this@shadow.toString()
}
