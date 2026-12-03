package koala.modifier

import kotlinx.css.Color
import kotlinx.css.Image

/** A card background that glows with [tint] at its center and fades toward the paper at its edges. */
fun cardGradientBg(tint: Var<Color>) = Image("radial-gradient(circle farthest-side, " +
    "${ColorMix(tint, 25, KoalaVar.PaperBg)}, 70%, ${ColorMix(tint, 15, KoalaVar.PaperBg)})")

/** A button background from [color], slightly darker and less saturated, keeping its hue. */
fun buttonBg(color: Var<Rgb>) = Color("oklch(from rgb($color) calc(l * 0.93) calc(c * 0.8) h)")

/** A gradient from [color] at [start] percent to transparent at [end] percent, left to right. */
fun fadeRight(color: Color, start: Int, end: Int) = Image("linear-gradient(to right, $color $start%, transparent $end%)")
