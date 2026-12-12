@file:Suppress("FunctionName")

package koala.modifier

import kotlinx.css.Border
import kotlinx.css.BorderStyle
import kotlinx.css.Color
import kotlinx.css.CssValue
import kotlinx.css.LinearDimension
import kotlinx.css.Padding
import kotlinx.css.properties.BoxShadow
import kotlinx.css.properties.BoxShadowInset
import kotlinx.css.properties.IterationCount
import kotlinx.css.properties.TextShadow
import kotlinx.css.properties.Time
import kotlinx.css.properties.Timing
import kotlinx.css.px

/** [rgb] at [alpha] opacity. */
fun Rgba(rgb: Var<Rgb>, alpha: Number) = Color("rgba($rgb, $alpha)")

fun Rgb(rgb: Var<Rgb>) = Color("rgb($rgb)")

fun Black(opacity: Number) = Color("rgba(0, 0, 0, $opacity)")

/** [color] at the perceived [lightness] from 0 to 1, keeping its chroma and hue. */
fun Oklch(color: Var<Rgb>, lightness: Double) = Color("oklch(from rgb($color) $lightness c h)")

/** [color] at the perceived lightness held in [lightness], keeping its chroma and hue. */
fun Oklch(color: Var<Rgb>, lightness: Var<Number>) = Color("oklch(from rgb($color) $lightness c h)")

/** The color at the perceived [lightness], [chroma] and [hue] held in the theme or given. */
fun Oklch(lightness: Var<Number>, chroma: Var<Number>, hue: Number) = Color("oklch($lightness $chroma $hue)")

fun Oklch(lightness: Number, chroma: Number, hue: Number, opacity: Number) = Color("oklch($lightness $chroma $hue / $opacity)")

/** [color] mixed in sRGB with [other], [color] taking [percent] of the mix. */
fun ColorMix(color: Color, percent: Int, other: Color) = Color("color-mix(in srgb, $color $percent%, $other)")

fun ColorMix(color: Var<Color>, percent: Int, other: Var<Color>) = Color("color-mix(in srgb, $color $percent%, $other)")

fun borderOf(width: LinearDimension, color: Var<Color>) = Border(width, BorderStyle.solid, color.color)

fun BoxShadow(opacity: Number, radius: LinearDimension) =
    BoxShadow(Black(opacity), 0.px, 0.px, radius, radius)

fun BoxShadowInset(opacity: Number, radius: LinearDimension) =
    BoxShadowInset(Black(opacity), 0.px, 0.px, radius, radius)

/** A text shadow of [color], dropped [offsetY] and blurred by [blur]. */
fun TextShadow(color: Color, offsetY: LinearDimension, blur: LinearDimension): TextShadow =
    object : TextShadow(color) {
        override val value = "0 $offsetY $blur $color"
    }

/** A `blur()` filter of [radius]. */
fun Blur(radius: LinearDimension) = Filter("blur($radius)")

/** A `drop-shadow()` filter of [color], dropped [offsetY] and blurred by [blur]. */
fun DropShadow(color: Color, offsetY: LinearDimension, blur: LinearDimension) =
    Filter("drop-shadow(0 $offsetY $blur $color)")

/** A value of the `filter` property. */
class Filter(value: String) : CssValue(value)

/** A value of the `animation` property. */
class AnimationValue(value: String) : CssValue(value) {
    companion object {
        val none = AnimationValue("none")
    }
}

/** The custom property [this] read as a [Color]. */
val Var<Color>.color get() = Color(toString())

fun Var<Rgb>.opacity(value: Number) = Rgba(this, value)

/** The custom property [this] read as a [LinearDimension]. */
val Var<LinearDimension>.length get() = LinearDimension(toString())

/** The custom property [this] read as a [BoxShadow], to place among other shadows. */
val Var<BoxShadow>.shadow: BoxShadow get() = object : BoxShadow() {
    override val value = this@shadow.toString()
}

/** The padding as its shorthand value, top, right, bottom and left. */
val Padding.value get() = "$top $right $bottom $left"

/** Sets the color scheme of an element and its children to [fg]. */
fun ColorScheme(fg: Var<Color>) = KoalaVar.ColorScheme.of(fg.color)

/** [count] spacing units. */
fun Units(count: Number) = LinearDimension("calc(${KoalaVar.Unit} * $count)")

/** [count] curve units, the page's curve applied to the spacing unit. */
fun Curves(count: Number) = LinearDimension("calc(${KoalaVar.CurveUnit} * $count)")

/** A transition of [property] over [duration] with [timing]. */
fun Transition(property: String, duration: Time = MagicStyle.MagicInterval, timing: Timing = MagicStyle.MagicEasing) =
    "$property $duration $timing"

/** An animation running [keyframes] over [duration] with [timing], repeated [iterations] times or once. */
fun Animation(keyframes: String, duration: Time, timing: Timing, iterations: IterationCount? = null) =
    AnimationValue(listOfNotNull(keyframes, duration, timing, iterations).joinToString(" "))

/** A translation by [x] and [y]. */
fun Translate(x: LinearDimension, y: LinearDimension) = "translate($x, $y)"
