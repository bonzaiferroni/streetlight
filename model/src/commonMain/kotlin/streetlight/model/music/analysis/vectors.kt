package streetlight.model.music.analysis

import kotlin.math.sqrt

/** The sum of the products of [a] and [b] at each index. */
internal fun dotOf(a: DoubleArray, b: DoubleArray): Double {
    var sum = 0.0
    for (index in a.indices) sum += a[index] * b[index]
    return sum
}

/** The length of [values] as a vector. */
internal fun lengthOf(values: DoubleArray) = sqrt(dotOf(values, values))

/** [values] scaled to unit length, unless all are 0. */
internal fun unitOf(values: DoubleArray): DoubleArray {
    val length = lengthOf(values)
    return if (length > 0) DoubleArray(values.size) { values[it] / length } else values.copyOf()
}
