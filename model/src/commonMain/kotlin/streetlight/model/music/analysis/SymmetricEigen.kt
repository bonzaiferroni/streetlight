package streetlight.model.music.analysis

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The eigenvalues of a symmetric matrix in [values], smallest first, each with its unit eigenvector, column `i` of
 * [vectors] belonging to `values[i]`.
 */
class SymmetricEigen(val values: DoubleArray, val vectors: Array<DoubleArray>) {
    /** The eigenvector of `values[index]`, one entry for each row of the matrix. */
    fun vector(index: Int) = DoubleArray(vectors.size) { vectors[it][index] }
}

/**
 * The [SymmetricEigen] of [matrix], which must be symmetric: reduced to tridiagonal form by Householder reflections,
 * then diagonalized by the implicit QL method, as in the public-domain JAMA library.
 */
fun symmetricEigenOf(matrix: Array<DoubleArray>): SymmetricEigen {
    val size = matrix.size
    val vectors = Array(size) { matrix[it].copyOf() }
    val diagonal = DoubleArray(size)
    val offDiagonal = DoubleArray(size)
    if (size == 0) return SymmetricEigen(diagonal, vectors)
    tridiagonalize(vectors, diagonal, offDiagonal)
    diagonalize(vectors, diagonal, offDiagonal)
    sortAscending(vectors, diagonal)
    return SymmetricEigen(diagonal, vectors)
}

/**
 * Reduces the symmetric matrix held in [v] to tridiagonal form by Householder reflections, leaving its [d]iagonal and
 * [e] below it, and in [v] the orthogonal matrix that does the reduction.
 */
private fun tridiagonalize(v: Array<DoubleArray>, d: DoubleArray, e: DoubleArray) {
    val n = d.size
    for (j in 0 until n) d[j] = v[n - 1][j]
    for (i in n - 1 downTo 1) {
        var scale = 0.0
        var h = 0.0
        for (k in 0 until i) scale += abs(d[k])
        if (scale == 0.0) {
            e[i] = d[i - 1]
            for (j in 0 until i) {
                d[j] = v[i - 1][j]
                v[i][j] = 0.0
                v[j][i] = 0.0
            }
        } else {
            for (k in 0 until i) {
                d[k] /= scale
                h += d[k] * d[k]
            }
            var f = d[i - 1]
            var g = sqrt(h).let { if (f > 0) -it else it }
            e[i] = scale * g
            h -= f * g
            d[i - 1] = f - g
            for (j in 0 until i) e[j] = 0.0
            for (j in 0 until i) {
                f = d[j]
                v[j][i] = f
                g = e[j] + v[j][j] * f
                for (k in j + 1 until i) {
                    g += v[k][j] * d[k]
                    e[k] += v[k][j] * f
                }
                e[j] = g
            }
            f = 0.0
            for (j in 0 until i) {
                e[j] /= h
                f += e[j] * d[j]
            }
            val hh = f / (h + h)
            for (j in 0 until i) e[j] -= hh * d[j]
            for (j in 0 until i) {
                f = d[j]
                g = e[j]
                for (k in j until i) v[k][j] -= f * e[k] + g * d[k]
                d[j] = v[i - 1][j]
                v[i][j] = 0.0
            }
        }
        d[i] = h
    }
    // accumulate the reflections
    for (i in 0 until n - 1) {
        v[n - 1][i] = v[i][i]
        v[i][i] = 1.0
        val h = d[i + 1]
        if (h != 0.0) {
            for (k in 0..i) d[k] = v[k][i + 1] / h
            for (j in 0..i) {
                var g = 0.0
                for (k in 0..i) g += v[k][i + 1] * v[k][j]
                for (k in 0..i) v[k][j] -= g * d[k]
            }
        }
        for (k in 0..i) v[k][i + 1] = 0.0
    }
    for (j in 0 until n) {
        d[j] = v[n - 1][j]
        v[n - 1][j] = 0.0
    }
    v[n - 1][n - 1] = 1.0
    e[0] = 0.0
}

/**
 * Diagonalizes the tridiagonal matrix of [d] and [e] by the implicit QL method, leaving its eigenvalues in [d] and
 * turning [v] into their eigenvectors.
 */
private fun diagonalize(v: Array<DoubleArray>, d: DoubleArray, e: DoubleArray) {
    val n = d.size
    for (i in 1 until n) e[i - 1] = e[i]
    e[n - 1] = 0.0
    var f = 0.0
    var largest = 0.0
    for (l in 0 until n) {
        largest = max(largest, abs(d[l]) + abs(e[l]))
        var m = l
        while (m < n - 1 && abs(e[m]) > EPSILON * largest) m++
        if (m > l) {
            var rounds = 0
            do {
                var g = d[l]
                var p = (d[l + 1] - g) / (2 * e[l])
                var r = hypot(p, 1.0).let { if (p < 0) -it else it }
                d[l] = e[l] / (p + r)
                d[l + 1] = e[l] * (p + r)
                val dl1 = d[l + 1]
                var h = g - d[l]
                for (i in l + 2 until n) d[i] -= h
                f += h
                p = d[m]
                var c = 1.0
                var c2 = c
                var c3 = c
                val el1 = e[l + 1]
                var s = 0.0
                var s2 = 0.0
                for (i in m - 1 downTo l) {
                    c3 = c2
                    c2 = c
                    s2 = s
                    g = c * e[i]
                    h = c * p
                    r = hypot(p, e[i])
                    e[i + 1] = s * r
                    s = e[i] / r
                    c = p / r
                    p = c * d[i] - s * g
                    d[i + 1] = h + s * (c * g + s * d[i])
                    for (k in 0 until n) {
                        h = v[k][i + 1]
                        v[k][i + 1] = s * v[k][i] + c * h
                        v[k][i] = c * v[k][i] - s * h
                    }
                }
                p = -s * s2 * c3 * el1 * e[l] / dl1
                e[l] = s * p
                d[l] = c * p
            } while (abs(e[l]) > EPSILON * largest && ++rounds < MAX_ROUNDS)
        }
        d[l] += f
        e[l] = 0.0
    }
}

/** Sorts the eigenvalues [d] smallest first, the columns of [v] with them. */
private fun sortAscending(v: Array<DoubleArray>, d: DoubleArray) {
    val n = d.size
    for (i in 0 until n - 1) {
        val k = (i until n).minBy { d[it] }
        if (k == i) continue
        d[k] = d[i].also { d[i] = d[k] }
        for (row in v) row[k] = row[i].also { row[i] = row[k] }
    }
}

private val EPSILON = 2.0.pow(-52)

// QL converges in a few rounds an eigenvalue; this bounds a matrix that is not symmetric or holds NaN
private const val MAX_ROUNDS = 60
