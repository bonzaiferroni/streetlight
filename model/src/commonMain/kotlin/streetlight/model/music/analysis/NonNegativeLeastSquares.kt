package streetlight.model.music.analysis

import kotlin.math.abs

/**
 * Explains a target as a sum of [columns], each scaled by a weight of 0 or more, as nearly as least squares allows, by
 * the active-set method of Lawson and Hanson. The columns are fixed and the targets many, so their products with each
 * other are worked out once.
 */
class NonNegativeLeastSquares(private val columns: List<DoubleArray>) {
    private val size = columns.size
    private val gram = Array(size) { i -> DoubleArray(size) { j -> dotOf(columns[i], columns[j]) } }

    /** The weight of each column whose sum lies nearest [target]. */
    fun solve(target: DoubleArray): DoubleArray {
        val reach = DoubleArray(size) { dotOf(columns[it], target) }
        val weights = DoubleArray(size)
        val isActive = BooleanArray(size)
        val tolerance = TOLERANCE * (reach.maxOfOrNull { abs(it) } ?: 0.0)
        repeat(MAX_ROUNDS_PER_COLUMN * size) {
            // the column that would lower the error fastest, among those held at 0
            val gradient = DoubleArray(size) { i -> reach[i] - (0 until size).sumOf { j -> gram[i][j] * weights[j] } }
            val next = (0 until size).filter { !isActive[it] && gradient[it] > tolerance }
                .maxByOrNull { gradient[it] } ?: return weights
            isActive[next] = true
            while (true) {
                val active = (0 until size).filter { isActive[it] }
                val solution = solveActive(active, reach)
                if (active.all { solution[it] > 0 }) {
                    active.forEach { weights[it] = solution[it] }
                    break
                }
                // step toward the solution only until the first weight reaches 0, then let that column go
                val step = active.filter { solution[it] <= 0 }.minOf { weights[it] / (weights[it] - solution[it]) }
                active.forEach { weights[it] += step * (solution[it] - weights[it]) }
                active.filter { weights[it] <= tolerance }.forEach {
                    weights[it] = 0.0
                    isActive[it] = false
                }
            }
        }
        return weights
    }

    /** The unconstrained least-squares weights of the [active] columns, the rest at 0. */
    private fun solveActive(active: List<Int>, reach: DoubleArray): DoubleArray {
        val system = Array(active.size) { row -> DoubleArray(active.size) { column -> gram[active[row]][active[column]] } }
        val solved = solveLinear(system, DoubleArray(active.size) { reach[active[it]] })
        return DoubleArray(size).also { weights -> active.forEachIndexed { index, column -> weights[column] = solved[index] } }
    }
}

/** The solution of [matrix] times x equals [values], by Gaussian elimination with partial pivoting, in place. */
private fun solveLinear(matrix: Array<DoubleArray>, values: DoubleArray): DoubleArray {
    val size = values.size
    for (pivot in 0 until size) {
        val best = (pivot until size).maxBy { abs(matrix[it][pivot]) }
        matrix[pivot] = matrix[best].also { matrix[best] = matrix[pivot] }
        values[pivot] = values[best].also { values[best] = values[pivot] }
        val lead = matrix[pivot][pivot]
        if (abs(lead) < SINGULAR) continue
        for (row in pivot + 1 until size) {
            val factor = matrix[row][pivot] / lead
            if (factor == 0.0) continue
            for (column in pivot until size) matrix[row][column] -= factor * matrix[pivot][column]
            values[row] -= factor * values[pivot]
        }
    }
    val solution = DoubleArray(size)
    for (row in size - 1 downTo 0) {
        val lead = matrix[row][row]
        if (abs(lead) < SINGULAR) continue
        val rest = (row + 1 until size).sumOf { matrix[row][it] * solution[it] }
        solution[row] = (values[row] - rest) / lead
    }
    return solution
}

// relative to the largest reach, below which a gain is taken for rounding
private const val TOLERANCE = 1e-10
private const val SINGULAR = 1e-12
private const val MAX_ROUNDS_PER_COLUMN = 3
