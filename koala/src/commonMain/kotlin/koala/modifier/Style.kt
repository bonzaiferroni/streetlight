package koala.modifier

/** A CSS property that a declaration sets, native as [Property] or custom as [Var]. */
sealed interface Style<T: Any> {
    val name: String
    val identifier: String
    val valueToString: ((T) -> String)?

    /** An [StyleValue] setting this property to [value]. */
    fun of(value: T) = StyleValue(this, value)
}
