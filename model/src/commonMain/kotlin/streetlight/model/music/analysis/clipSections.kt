package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import kotlin.math.max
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
 * what repeats changes, each bound moved to a downbeat, and lettered alike when one plays the other again, neighbors
 * of one letter being one section.
 */
fun clipSectionsOf(grid: BeatGrid, features: BeatFeatures): List<ClipSection> {
    val size = grid.beatSeconds.size
    if (size < MIN_BEATS) return if (size == 0) emptyList() else listOf(ClipSection(0, size, letterOf(0)))

    val foote = zScoresOf(footeNoveltyOf(similarityOf(features)))
    val structure = zScoresOf(structuralNoveltyOf(recurrenceOf(features.chroma)))
    val peaks = noveltyPeaksOf(DoubleArray(size) { foote[it] + structure[it] }).filter { it > 0 }
    val bounds = listOf(0) + peaks.snappedToBars(grid, features) + size
    val alignments = alignmentsOf(similarityOf(features, smoothingBeats = 1), bounds)
    val groups = groupsOf(alignments, bounds.zipWithNext { from, to -> to - from })
    return bounds.zipWithNext().mapIndexed { index, (from, to) -> ClipSection(from, to, letterOf(groups[index])) }
        .merged()
}

/**
 * How alike each pair of the segments between [bounds] sound in [similarity], from 0 to 1: the mean likeness of their
 * beats, aligned at the offset within [ALIGNMENT_REACH_BEATS] that matches them best, over the length of the shorter.
 */
private fun alignmentsOf(similarity: BeatMatrix, bounds: List<Int>): BeatMatrix {
    val count = bounds.size - 1
    val alignments = Array(count) { DoubleArray(count) { 1.0 } }
    for (i in 0 until count) for (j in 0 until i) {
        val span = min(bounds[i + 1] - bounds[i], bounds[j + 1] - bounds[j])
        alignments[i][j] = alignmentOf(similarity, bounds[i], bounds[j], span)
        alignments[j][i] = alignments[i][j]
    }
    return alignments
}

/** How alike the [span] beats from [firstStart] sound to those from [secondStart] in [similarity], at their best offset. */
private fun alignmentOf(similarity: BeatMatrix, firstStart: Int, secondStart: Int, span: Int): Double =
    (-ALIGNMENT_REACH_BEATS..ALIGNMENT_REACH_BEATS).maxOf { offset ->
        val from = secondStart + offset
        // a window laid over the other's own beats would match itself
        if (from < firstStart + span && firstStart < from + span) return@maxOf 0.0
        val steps = (0 until span).filter { from + it in similarity.indices }
        if (2 * steps.size < span) 0.0 else steps.sumOf { similarity[firstStart + it][from + it] } / steps.size
    }

/**
 * A group for each segment of [alignments], counted in the order the groups are first heard. Two segments share one
 * when their alignment stands [ALIKE_SPREADS] spreads above the clip's typical pair and the shorter of their
 * [lengths] is at least [UNDERLAP_SHARE] of the longer, so a segment shares a group only with one that covers it.
 */
private fun groupsOf(alignments: BeatMatrix, lengths: List<Int>): List<Int> {
    val pairs = alignments.indices.flatMap { i -> (0 until i).map { j -> alignments[i][j] } }
    if (pairs.isEmpty()) return alignments.indices.toList()
    val mean = pairs.average()
    val threshold = mean + ALIKE_SPREADS * sqrt(pairs.sumOf { (it - mean) * (it - mean) } / pairs.size)

    val roots = IntArray(alignments.size) { it }
    fun rootOf(segment: Int): Int = if (roots[segment] == segment) segment else rootOf(roots[segment])
    for (i in alignments.indices) for (j in 0 until i) {
        val covered = min(lengths[i], lengths[j]) >= UNDERLAP_SHARE * max(lengths[i], lengths[j])
        if (covered && alignments[i][j] >= threshold) roots[rootOf(i)] = rootOf(j)
    }
    val order = mutableMapOf<Int, Int>()
    return alignments.indices.map { order.getOrPut(rootOf(it)) { order.size } }
}

/**
 * These bounds each moved to the downbeat of [grid] within half a bar where the bars before and after differ most in
 * [features], in order and without repeats. A bound lands a beat or two off the bar line, early where a chord is
 * pushed ahead of it and late where the long novelty kernel lags, and the contrast tells which way.
 */
private fun List<Int>.snappedToBars(grid: BeatGrid, features: BeatFeatures): List<Int> {
    val size = grid.beatSeconds.size
    val reach = grid.time.beats / 2
    val timbre = standardized(features.timbre)
    return map { beat ->
        val downbeats = (beat - reach..beat + reach).filter { it in 1 until size && grid.isDownbeat(it) }
        downbeats.maxByOrNull { contrastAt(it, features.chroma, timbre, grid.time.beats) } ?: beat
    }.distinct().sorted()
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

/** The letter of the section heard [index]th: A, B, C and so on. */
private fun letterOf(index: Int) = ('A' + index).toString()

// the fewest beats in which a section can be told from the next
private const val MIN_BEATS = 32
private const val CONTRAST_BARS = 2

// a repeat may come in up to two bars off from where the bounds put it
private const val ALIGNMENT_REACH_BEATS = 8

// repeats of a section stand well above the clip's typical pair of segments; a section only like the others does not
private const val ALIKE_SPREADS = 1.5
private const val UNDERLAP_SHARE = 0.5
