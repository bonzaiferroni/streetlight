package streetlight.model.music.analysis

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A square matrix over the beats of a recording, row and column `i` both standing for beat `i`. */
internal typealias BeatMatrix = Array<DoubleArray>

/**
 * How alike each pair of beats of [features] sound, from 0 to 1: half by harmony, half by tone color, each smoothed
 * over [smoothingBeats] so a passing chord or strum does not split what repeats.
 */
internal fun similarityOf(features: BeatFeatures, smoothingBeats: Int = SMOOTHING_BEATS): BeatMatrix {
    val chroma = medianSmoothed(features.chroma, smoothingBeats).map { unitOf(it) }
    val timbre = standardized(medianSmoothed(features.timbre, smoothingBeats)).map { unitOf(it) }
    return Array(chroma.size) { i ->
        DoubleArray(chroma.size) { j -> (dotOf(chroma[i], chroma[j]) + (dotOf(timbre[i], timbre[j]) + 1) / 2) / 2 }
    }
}

/**
 * Foote's novelty of each beat of [similarity]: how much the beats before it resemble each other and those after it
 * each other, more than either half resembles the other, read through a checkerboard [FOOTE_HALF] beats on a side,
 * tapered toward its corners.
 */
internal fun footeNoveltyOf(similarity: BeatMatrix): DoubleArray {
    val size = similarity.size
    val offsets = DoubleArray(2 * FOOTE_HALF) { it - FOOTE_HALF + 0.5 }
    val taper = DoubleArray(offsets.size) { exp(-0.5 * (offsets[it] / (FOOTE_HALF / 2.0)).let { x -> x * x }) }
    return DoubleArray(size) { beat ->
        var sum = 0.0
        for (a in offsets.indices) {
            val row = similarity[(beat - FOOTE_HALF + a).coerceIn(0, size - 1)]
            for (b in offsets.indices) {
                val sign = if ((offsets[a] > 0) == (offsets[b] > 0)) 1 else -1
                sum += row[(beat - FOOTE_HALF + b).coerceIn(0, size - 1)] * taper[a] * taper[b] * sign
            }
        }
        sum
    }
}

/**
 * Which beats of [chroma] repeat which others, 1 where they do and 0 elsewhere: two beats repeat when each, with the
 * three beats before it, is among the nearest of the other's neighbors, beats close in time aside. Lone matches that
 * do not run along a diagonal, as a repeated passage does, are filtered out.
 */
internal fun recurrenceOf(chroma: List<DoubleArray>): BeatMatrix {
    val size = chroma.size
    val units = chroma.map { unitOf(it) }
    val embedded = List(size) { beat ->
        unitOf((DELAY_BEATS - 1 downTo 0).flatMap { units[max(0, beat - it)].asList() }.toDoubleArray())
    }
    val neighbors = max(3, 2 * ceil(sqrt(size.toDouble())).toInt())
    val nearest = List(size) { i ->
        (0 until size).filter { j -> abs(i - j) > NEAR_BEATS }
            .sortedByDescending { j -> dotOf(embedded[i], embedded[j]) }
            .take(neighbors).toSet()
    }
    val mutual = Array(size) { i -> DoubleArray(size) { j -> if (j in nearest[i] && i in nearest[j]) 1.0 else 0.0 } }
    // in time-lag form a repeated passage runs down a column; a median along time keeps the runs, not lone matches
    val lags = medianSmoothed(toLag(mutual).toList(), PATH_BEATS).toTypedArray()
    val filtered = fromLag(lags)
    return Array(size) { i -> DoubleArray(size) { j -> max(filtered[i][j], filtered[j][i]) } }
}

/**
 * The structural novelty of each beat of [recurrence], after Serrà and others: how much what repeats changes into the
 * beat, read from the time-lag form of [recurrence] blurred along time.
 */
internal fun structuralNoveltyOf(recurrence: BeatMatrix): DoubleArray {
    val lags = blurred(toLag(recurrence), STRUCTURE_SIGMA_BEATS, LAG_SIGMA)
    return DoubleArray(lags.size) { beat ->
        if (beat == 0) 0.0 else sqrt(lags[beat].indices.sumOf { (lags[beat][it] - lags[beat - 1][it]).let { d -> d * d } })
    }
}

/** The beats where [curve] peaks above its mean, each the highest within [PEAK_SPREAD_BEATS] either side. */
internal fun noveltyPeaksOf(curve: DoubleArray): List<Int> {
    val mean = curve.average()
    return curve.indices.filter { beat ->
        val window = max(0, beat - PEAK_SPREAD_BEATS)..min(curve.size - 1, beat + PEAK_SPREAD_BEATS)
        curve[beat] > mean && window.all { curve[it] <= curve[beat] }
    }
}

/** [values] less their mean, in units of their spread. */
internal fun zScoresOf(values: DoubleArray): DoubleArray {
    val mean = values.average()
    val spread = sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
    return DoubleArray(values.size) { (values[it] - mean) / (spread + 1e-9) }
}

/**
 * Each row of [rows] as the median of each column over [size] rows around it, the upper of the middle two for an even
 * [size], rows past either end mirrored back in.
 */
internal fun medianSmoothed(rows: List<DoubleArray>, size: Int): List<DoubleArray> {
    if (rows.isEmpty()) return rows
    val before = size / 2
    return rows.indices.map { row ->
        DoubleArray(rows[row].size) { column ->
            val window = DoubleArray(size) { rows[mirrored(row - before + it, rows.size)][column] }
            window.sort()
            window[size / 2]
        }
    }
}

/** Each column of [rows] less its mean, in units of its spread. */
internal fun standardized(rows: List<DoubleArray>): List<DoubleArray> {
    if (rows.isEmpty()) return rows
    val columns = rows.first().indices
    val means = columns.map { column -> rows.sumOf { it[column] } / rows.size }
    val spreads = columns.map { column -> sqrt(rows.sumOf { (it[column] - means[column]).let { d -> d * d } } / rows.size) }
    return rows.map { row -> DoubleArray(row.size) { (row[it] - means[it]) / (spreads[it] + 1e-9) } }
}

/** [index] mirrored back inside a range of [size], an edge row counted once more as it reflects. */
private fun mirrored(index: Int, size: Int): Int {
    if (size == 1) return 0
    var at = index
    while (at < 0 || at >= size) at = if (at < 0) -at - 1 else 2 * size - at - 1
    return at
}

/** [matrix] with row `i` turned so its column `j` holds what `matrix[i][i + j]` held, wrapping past the end. */
private fun toLag(matrix: BeatMatrix) = Array(matrix.size) { i -> DoubleArray(matrix.size) { j -> matrix[i][(i + j) % matrix.size] } }

/** The inverse of [toLag]. */
private fun fromLag(lags: BeatMatrix) = Array(lags.size) { i ->
    DoubleArray(lags.size) { j -> lags[i][(j - i).mod(lags.size)] }
}

/** [matrix] blurred by a Gaussian of [rowSigma] down its rows and [columnSigma] across, edges mirrored back in. */
private fun blurred(matrix: BeatMatrix, rowSigma: Double, columnSigma: Double): BeatMatrix {
    val rowKernel = gaussianOf(rowSigma)
    val columnKernel = gaussianOf(columnSigma)
    val rows = matrix.size
    val columns = matrix.firstOrNull()?.size ?: 0
    val across = Array(rows) { i ->
        DoubleArray(columns) { j ->
            columnKernel.indices.sumOf { k -> columnKernel[k] * matrix[i][mirrored(j + k - columnKernel.size / 2, columns)] }
        }
    }
    return Array(rows) { i ->
        DoubleArray(columns) { j ->
            rowKernel.indices.sumOf { k -> rowKernel[k] * across[mirrored(i + k - rowKernel.size / 2, rows)][j] }
        }
    }
}

/** The weights of a Gaussian of [sigma], reaching four sigmas either side and summing to 1. */
private fun gaussianOf(sigma: Double): DoubleArray {
    val radius = (4 * sigma).roundToInt()
    val weights = DoubleArray(2 * radius + 1) { exp(-0.5 * ((it - radius) / sigma).let { x -> x * x }) }
    val total = weights.sum()
    return DoubleArray(weights.size) { weights[it] / total }
}

private const val SMOOTHING_BEATS = 8
private const val FOOTE_HALF = 16
private const val DELAY_BEATS = 4
private const val NEAR_BEATS = 3
private const val PATH_BEATS = 7
private const val STRUCTURE_SIGMA_BEATS = 8.0
private const val LAG_SIGMA = 0.5
private const val PEAK_SPREAD_BEATS = 16
