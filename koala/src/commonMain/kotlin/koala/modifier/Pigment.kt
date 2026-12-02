package koala.modifier

/**
 * Colors spaced evenly around the oklch wheel, each known by its [hue] in degrees, made into paint at the lightness
 * and chroma of the theme.
 */
enum class Pigment(val hue: Double) {
    Coral(20.0),
    Gold(92.0),
    Green(164.0),
    Blue(236.0),
    Violet(308.0);

    /** The pigment as paint, at the theme's paint lightness and chroma. */
    val paint get() = Oklch(ThemeVars.PaintLightness, ThemeVars.PaintChroma, hue)
}
