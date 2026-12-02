package koala.modifier

import kotlinx.css.Color
import kotlinx.css.Image

/** A card background that glows with [tint] at its center and fades toward the paper at its edges. */
fun cardGradientBg(tint: Property<Color>) = Image("radial-gradient(circle farthest-side, " +
    "${ColorMix(tint, 25, KoalaVar.PaperBg)}, 70%, ${ColorMix(tint, 15, KoalaVar.PaperBg)})")
