package koala.modifier

import kotlinx.css.Color
import kotlin.jvm.JvmInline

sealed interface CssVar {
    val name: String
    val expression: String get() = "var(--$name)"
}

/** A theme color held whole in the custom property `--[name]` */
@JvmInline
value class ColorVar(override val name: String): CssVar {
    override fun toString() = expression

    fun set(value: Color) = assignment(value.toString())
    fun set(value: ColorVar) = assignment(value.toString())
    fun set(value: Rgb) = assignment("rgb($value)")
    fun set(value: Rgb, alpha: Number) = assignment("rgba($value, $alpha)")
    fun set(value: RgbVar) = assignment("rgb($value)")
    fun set(value: RgbVar, alpha: Number) = assignment("rgba($value, $alpha)")
}

@JvmInline
value class NumberVar(override val name: String): CssVar {
    override fun toString() = expression

    fun set(value: Number) = assignment(value.toString())
}

@JvmInline
value class RgbVar(override val name: String): CssVar {
    override fun toString() = expression

    fun set(value: Rgb) = assignment(value.toString())
}

private fun CssVar.assignment(value: String) = "--${name}: $value;"