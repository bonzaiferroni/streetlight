package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A section of a clip heard by self-similarity, from beat [startBeat] up to [endBeat] of its [BeatGrid], named by
 * [letter] so that sections sounding alike share it: A for the first heard, B for the next unlike it, and so on.
 */
@Serializable
data class ClipSection(val startBeat: Int, val endBeat: Int, val letter: String)

/**
 * The sections of a clip on [grid], heard in [features]: bounded where its harmony and tone color change and where
 * what repeats changes, each bound moved to a downbeat, and lettered by which sound alike, after McFee and Ellis's
 * Laplacian segmentation.
 */
fun clipSectionsOf(grid: BeatGrid, features: BeatFeatures): List<ClipSection> {
    val size = grid.beatSeconds.size
    if (size < MIN_BEATS) return if (size == 0) emptyList() else listOf(ClipSection(0, size, letterOf(0)))
    val recurrence = recurrenceOf(features.chroma)
    val foote = zScoresOf(footeNoveltyOf(similarityOf(features)))
    val structure = zScoresOf(structuralNoveltyOf(recurrence))
    val bounds = noveltyPeaksOf(DoubleArray(size) { foote[it] + structure[it] }).filter { it > 0 }
    val edges = listOf(0) + bounds + size
    val embedding = embeddingOf(recurrence, features.timbre)
    val means = edges.zipWithNext { from, to ->
        val span = embedding.subList(from, to)
        DoubleArray(LETTERS) { dimension -> span.sumOf { it[dimension] } / span.size }
    }
    val groups = clustersOf(means, min(LETTERS, means.size))
    val segments = edges.zipWithNext().mapIndexed { index, (from, to) -> ClipSection(from, to, groups[index].toString()) }
    return segments.snappedToBars(grid, features).merged().relettered()
}

/**
 * Each beat placed among the others by how they repeat and follow one another: the eigenvectors of the smallest
 * eigenvalues of the normalized Laplacian of [recurrence] joined with the path from each beat of [timbre] to the next,
 * smoothed over [EMBEDDING_SMOOTHING_BEATS], the first [LETTERS] dimensions of each beat scaled to unit length.
 */
private fun embeddingOf(recurrence: BeatMatrix, timbre: List<DoubleArray>): List<DoubleArray> {
    val size = recurrence.size
    val path = pathOf(timbre)
    val recurrenceDegrees = DoubleArray(size) { recurrence[it].sum() }
    val pathDegrees = DoubleArray(size) { path[it].sum() }
    val totals = DoubleArray(size) { recurrenceDegrees[it] + pathDegrees[it] }
    // weighs repetition against succession so that each beat's two kinds of link count about equally
    val share = dotOf(pathDegrees, totals) / dotOf(totals, totals)
    val links = Array(size) { i -> DoubleArray(size) { j -> share * recurrence[i][j] + (1 - share) * path[i][j] } }
    val degrees = DoubleArray(size) { links[it].sum().takeIf { degree -> degree > 0 } ?: 1.0 }
    val laplacian = Array(size) { i ->
        DoubleArray(size) { j -> (if (i == j) 1.0 else 0.0) - links[i][j] / sqrt(degrees[i] * degrees[j]) }
    }
    val eigen = symmetricEigenOf(laplacian)
    val columns = List(size) { beat -> DoubleArray(LETTERS) { eigen.vectors[beat][it] } }
    return medianSmoothed(columns, EMBEDDING_SMOOTHING_BEATS).map { unitOf(it) }
}

/**
 * Links from each beat of [timbre] to the next, stronger the less the tone color changes between them, as a symmetric
 * matrix.
 */
private fun pathOf(timbre: List<DoubleArray>): BeatMatrix {
    val size = timbre.size
    val rows = standardized(timbre)
    val steps = DoubleArray(maxOf(0, size - 1)) { beat ->
        rows[beat].indices.sumOf { (rows[beat + 1][it] - rows[beat][it]).let { d -> d * d } }
    }
    val typical = steps.sorted().let { if (it.isEmpty()) 1.0 else it[it.size / 2].takeIf { median -> median > 0 } ?: 1.0 }
    return Array(size) { i ->
        DoubleArray(size) { j ->
            when (j) {
                i + 1 -> exp(-steps[i] / typical)
                i - 1 -> exp(-steps[j] / typical)
                else -> 0.0
            }
        }
    }
}

/**
 * The cluster of each of [points], at most [count] clusters by k-means: begun from the first point and each next point
 * farthest from those chosen, then each point moved to its nearest center and each center to its points' mean until
 * nothing moves. Clusters whose centers lie within [JOINED_DISTANCE] are then joined, nearest first, so a song of
 * fewer kinds of section than [count] is not split into more. Clusters are numbered in the order their first points
 * appear.
 */
private fun clustersOf(points: List<DoubleArray>, count: Int): List<Int> {
    val distance = { a: DoubleArray, b: DoubleArray -> a.indices.sumOf { (a[it] - b[it]).let { d -> d * d } } }
    val centers = mutableListOf(points.first())
    while (centers.size < count) centers.add(points.maxBy { point -> centers.minOf { distance(it, point) } })
    var groups = List(points.size) { -1 }
    for (round in 0 until MAX_CLUSTER_ROUNDS) {
        val next = points.map { point -> centers.indices.minBy { distance(centers[it], point) } }
        if (next == groups) break
        groups = next
        for (group in centers.indices) {
            val members = points.filterIndexed { index, _ -> groups[index] == group }
            if (members.isEmpty()) continue
            centers[group] = DoubleArray(members.first().size) { dimension -> members.sumOf { it[dimension] } / members.size }
        }
    }
    val joined = joinedNear(groups, centers)
    val order = mutableMapOf<Int, Int>()
    return joined.map { order.getOrPut(it) { order.size } }
}

/** [groups] with the two groups of the nearest [centers] joined, again and again while they lie within [JOINED_DISTANCE]. */
private fun joinedNear(groups: List<Int>, centers: List<DoubleArray>): List<Int> {
    val distance = { a: DoubleArray, b: DoubleArray -> sqrt(a.indices.sumOf { (a[it] - b[it]).let { d -> d * d } }) }
    var joined = groups
    val live = centers.indices.filter { it in groups }.associateWith { centers[it] }.toMutableMap()
    while (live.size > 1) {
        val pairs = live.keys.flatMap { a -> live.keys.filter { it > a }.map { b -> a to b } }
        val (kept, gone) = pairs.minBy { (a, b) -> distance(live.getValue(a), live.getValue(b)) }
        if (distance(live.getValue(kept), live.getValue(gone)) >= JOINED_DISTANCE) break
        joined = joined.map { if (it == gone) kept else it }
        live[kept] = DoubleArray(live.getValue(kept).size) { (live.getValue(kept)[it] + live.getValue(gone)[it]) / 2 }
        live.remove(gone)
    }
    return joined
}

/**
 * These sections with each start moved to the downbeat of [grid] within half a bar where the bars before and after
 * differ most in [features], those left empty dropped. A bound lands a beat or two off the bar line, early where a
 * chord is pushed ahead of it and late where the long novelty kernel lags, and the contrast tells which way.
 */
private fun List<ClipSection>.snappedToBars(grid: BeatGrid, features: BeatFeatures): List<ClipSection> {
    val size = grid.beatSeconds.size
    val reach = grid.time.beats / 2
    val timbre = standardized(features.timbre)
    val snap = { beat: Int ->
        val downbeats = (beat - reach..beat + reach).filter { it in 1 until size && grid.isDownbeat(it) }
        downbeats.maxByOrNull { contrastAt(it, features.chroma, timbre, grid.time.beats) } ?: beat
    }
    val starts = map { if (it.startBeat == 0) 0 else snap(it.startBeat) }
    return mapIndexed { index, section -> section.copy(startBeat = starts[index], endBeat = starts.getOrNull(index + 1) ?: size) }
        .filter { it.startBeat < it.endBeat }
}

/**
 * How unlike the [CONTRAST_BARS] bars before [beat] are to those from it, by [chroma] and by [timbre], or nothing
 * without a bar of [beatsPerBar] on each side.
 */
private fun contrastAt(beat: Int, chroma: List<DoubleArray>, timbre: List<DoubleArray>, beatsPerBar: Int): Double {
    val from = maxOf(0, beat - CONTRAST_BARS * beatsPerBar)
    val to = minOf(chroma.size, beat + CONTRAST_BARS * beatsPerBar)
    if (beat - from < beatsPerBar || to - beat < beatsPerBar) return Double.NEGATIVE_INFINITY
    val mean = { rows: List<DoubleArray> -> unitOf(DoubleArray(rows.first().size) { d -> rows.sumOf { it[d] } / rows.size }) }
    val unlike = { rows: List<DoubleArray> -> 1 - dotOf(mean(rows.subList(from, beat)), mean(rows.subList(beat, to))) }
    return unlike(chroma) + unlike(timbre)
}

/** These sections with neighbors of one letter joined, a section split in two being one section. */
private fun List<ClipSection>.merged() = fold(emptyList<ClipSection>()) { joined, section ->
    val last = joined.lastOrNull()
    if (last?.letter == section.letter) joined.dropLast(1) + last.copy(endBeat = section.endBeat) else joined + section
}

/** These sections lettered anew in the order their letters first appear: A, then B, and so on. */
private fun List<ClipSection>.relettered(): List<ClipSection> {
    val order = mutableMapOf<String, String>()
    return map { it.copy(letter = order.getOrPut(it.letter) { letterOf(order.size) }) }
}

/** The letter of the section heard [index]th: A, B, C and so on. */
private fun letterOf(index: Int) = ('A' + index).toString()

// the most kinds of section told apart: verse, chorus and bridge, or an instrumental beside two
private const val LETTERS = 3

// the fewest beats in which a section can be told from the next
private const val MIN_BEATS = 32
private const val EMBEDDING_SMOOTHING_BEATS = 9
private const val MAX_CLUSTER_ROUNDS = 100

// between unit-length beat placements: repeats of one section sit near 0.1, different sections past 1
private const val JOINED_DISTANCE = 0.4
private const val CONTRAST_BARS = 2
