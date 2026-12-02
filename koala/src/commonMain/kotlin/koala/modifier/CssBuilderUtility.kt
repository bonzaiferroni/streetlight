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
fun ColorVar.set(value: Color) = css.setCustomProperty(name, value)

context(css: CssBuilder)
fun ColorVar.set(value: ColorVar) = css.put("--$name", value.expression)

context(css: CssBuilder)
fun RgbVar.set(value: Rgb) = css.put("--$name", value.toString())

context(css: CssBuilder)
fun BorderVar.set(value: Border) = css.setCustomProperty(name, value)

context(css: CssBuilder)
fun LengthVar.set(value: LinearDimension) = css.setCustomProperty(name, value)

context(css: CssBuilder)
fun PaddingVar.set(value: Padding) = with(value) { css.put("--$name", "$top $right $bottom $left") }

context(css: CssBuilder)
fun ImageVar.set(value: Image) = css.setCustomProperty(name, value)

context(css: CssBuilder)
fun NumberVar.set(value: Number) = css.put("--$name", value.toString())

context(css: CssBuilder)
fun BoxShadowVar.set(vararg values: BoxShadow) = css.put("--$name", values.joinToString())

context(css: CssBuilder)
fun TextShadowVar.set(vararg values: TextShadow) = css.put("--$name", values.joinToString())

context(css: CssBuilder)
fun FilterVar.set(value: Filter) = css.setCustomProperty(name, value)
