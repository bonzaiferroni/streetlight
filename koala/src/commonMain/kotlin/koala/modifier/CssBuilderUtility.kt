package koala.modifier

import kotlinx.css.Border
import kotlinx.css.Color
import kotlinx.css.CssBuilder
import kotlinx.css.Image
import kotlinx.css.LinearDimension
import kotlinx.css.Padding
import kotlinx.css.properties.BoxShadow
import kotlinx.css.properties.TextShadow

context(css: CssBuilder)
fun Property<Color>.set(value: Color) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<Color>.set(value: Property<Color>) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<Rgb>.set(value: Rgb) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<Border>.set(value: Border) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<LinearDimension>.set(value: LinearDimension) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<Padding>.set(value: Padding) = with(value) { css.put(identifier, "$top $right $bottom $left") }

context(css: CssBuilder)
fun Property<Image>.set(value: Image) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<Number>.set(value: Number) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Property<BoxShadow>.set(vararg values: BoxShadow) = css.put(identifier, values.joinToString())

context(css: CssBuilder)
fun Property<TextShadow>.set(vararg values: TextShadow) = css.put(identifier, values.joinToString())

context(css: CssBuilder)
fun Property<Filter>.set(value: Filter) = css.put(identifier, value.toString())
