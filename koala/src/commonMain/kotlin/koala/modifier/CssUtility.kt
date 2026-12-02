package koala.modifier

import kotlinx.css.Color

/** [rgb] at [alpha] opacity. */
fun Rgba(rgb: RgbVar, alpha: Number) = Color("rgba($rgb, $alpha)")

fun Rgb(rgb: RgbVar) = Color("rgb($rgb)")

/** [color] at the perceived [lightness] from 0 to 1, keeping its chroma and hue. */
fun Oklch(color: ColorVar, lightness: Double) = Color("oklch(from rgb($color) $lightness c h)")

/** [color] at the perceived lightness held in [lightness], keeping its chroma and hue. */
fun Oklch(color: ColorVar, lightness: NumberVar) = Color("oklch(from rgb($color) $lightness c h)")

/** The color at the perceived [lightness], [chroma] and [hue] held in the theme or given. */
fun Oklch(hue: Number, lightness: ColorVar, chroma: ColorVar) = Color("oklch($lightness $chroma $hue)")

fun Oklch(lightness: Number, chroma: Number, hue: Number, opacity: Number) = Color("oklch($lightness $chroma $hue / $opacity)")

/** [color] mixed in sRGB with [other], [color] taking [percent] of the mix. */
fun ColorMix(color: Color, percent: Int, other: Color) = Color("color-mix(in srgb, $color $percent%, $other)")

fun ColorMix(color: ColorVar, percent: Int, other: ColorVar) = Color("color-mix(in srgb, $color $percent%, $other)")