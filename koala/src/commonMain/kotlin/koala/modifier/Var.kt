package koala.modifier

/** A custom CSS property, written `--[name]`, which reads as its value, `var(--[name])`. */
data class Var<T: Any>(
    override val name: String,
    override val valueToString: ((T) -> String)? = null,
) : Style<T> {
    override val identifier get() = "--$name"

    override fun toString() = "var($identifier)"
}

/** This custom property's value, or [fallback] where it is unset. */
fun <T: Any> Var<T>.or(fallback: T) =
    "var($identifier, ${valueToString?.invoke(fallback) ?: styleValueOf(fallback)})"