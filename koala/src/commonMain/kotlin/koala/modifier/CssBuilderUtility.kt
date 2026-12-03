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
fun Var<Color>.set(value: Color) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<Color>.set(value: Var<Color>) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<Rgb>.set(value: Rgb) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<Border>.set(value: Border) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<LinearDimension>.set(value: LinearDimension) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<Padding>.set(value: Padding) = css.put(identifier, value.value)

context(css: CssBuilder)
fun Var<Image>.set(value: Image) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<Number>.set(value: Number) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<AnimationValue>.set(value: AnimationValue) = css.put(identifier, value.toString())

context(css: CssBuilder)
fun Var<BoxShadow>.set(vararg values: BoxShadow) = css.put(identifier, values.joinToString())

context(css: CssBuilder)
fun Var<TextShadow>.set(vararg values: TextShadow) = css.put(identifier, values.joinToString())

context(css: CssBuilder)
fun Var<Filter>.set(value: Filter) = css.put(identifier, value.toString())
