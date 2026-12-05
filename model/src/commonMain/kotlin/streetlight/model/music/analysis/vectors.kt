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

/** The mean of [values] over [width] around each, counting values past either end as 0. */
internal fun runningMeanOf(values: DoubleArray, width: Int): DoubleArray {
    val before = width / 2
    return DoubleArray(values.size) { index ->
        var sum = 0.0
        for (other in index - before until index - before + width) if (other in values.indices) sum += values[other]
        sum / width
    }
}

/** [values] scaled to unit length, unless all are 0. */
internal fun unitOf(values: DoubleArray): DoubleArray {
    val length = lengthOf(values)
    return if (length > 0) DoubleArray(values.size) { values[it] / length } else values.copyOf()
}
