package koala.modifier

import kotlinx.css.Color
import kotlinx.css.LinearDimension
import kotlinx.css.properties.BoxShadow
import kotlin.jvm.JvmInline

sealed interface CssVar {
    val name: String
    val expression: String get() = "var(--$name)"
}

/** A theme color held whole in the custom property `--[name]` */
@JvmInline
value class ColorVar(override val name: String): CssVar {
    val color get() = Color(expression)

    override fun toString() = expression
}

@JvmInline
value class NumberVar(override val name: String): CssVar {
    override fun toString() = expression
}

@JvmInline
value class RgbVar(override val name: String): CssVar {
    override fun toString() = expression
}

@JvmInline
value class BorderVar(override val name: String): CssVar {
    override fun toString() = expression
}

@JvmInline
value class BoxShadowVar(override val name: String): CssVar {
    val shadow: BoxShadow get() = object : BoxShadow() {
        override val value = expression
    }

    override fun toString() = expression
}

@JvmInline
value class TextShadowVar(override val name: String): CssVar {
    override fun toString() = expression
}

@JvmInline
value class FilterVar(override val name: String): CssVar {
    override fun toString() = expression
}

@JvmInline
value class LengthVar(override val name: String): CssVar {
    val length get() = LinearDimension(expression)

    override fun toString() = expression
}

@JvmInline
value class PaddingVar(override val name: String): CssVar {
    override fun toString() = expression
}

@JvmInline
value class ImageVar(override val name: String): CssVar {
    override fun toString() = expression
}
