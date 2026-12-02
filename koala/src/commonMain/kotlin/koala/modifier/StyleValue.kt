@file:Suppress("FunctionName")

package koala.modifier

import kotlinx.css.Color
import kotlinx.css.LinearDimension

/** A [style] set to [value] in an element's inline style. */
data class StyleValue<T: Any>(val style: Style<T>, val value: T): Modifier {
    val stringValue get() = style.valueToString?.invoke(value) ?: styleValueOf(value)

    override fun toString() = "${style.identifier}: $stringValue"
}

/** The property set to [value] multiples of `--unit`. */
operator fun Style<LinearDimension>.invoke(value: Number) = of(LinearDimension("calc(var(--unit) * $value)"))
/** The property set to [value] multiples of `--curve-unit`, the unit scaled by the page's curve. */
fun Style<LinearDimension>.curve(value: Number) = of(LinearDimension("calc(var(--curve-unit) * $value)"))
/** The property set to [value]. */
operator fun Style<LinearDimension>.invoke(value: LinearDimension) = of(value)
operator fun Style<Color>.invoke(value: Color) = of(value)
