package streetlight.model.music.analysis

import kotlin.math.max

/** How a recording sounds on each beat of a [BeatGrid]: its harmony as [chroma] and its tone color as [timbre]. */
class BeatFeatures(val chroma: List<DoubleArray>, val timbre: List<DoubleArray>)

/** The [BeatFeatures] of [grid]: the chroma of [notes] and the frames of [timbre], each averaged over every beat. */
fun beatFeaturesOf(grid: BeatGrid, notes: NoteActivations, timbre: Timbre): BeatFeatures {
    val edges = beatEdgesOf(grid.beatSeconds)
    return BeatFeatures(
        chroma = notes.chromaFrames().averagedBetween(edges, notes.timeline),
        timbre = timbre.frames.averagedBetween(edges, timbre.timeline),
    )
}

/** [beatSeconds] with the end of the last beat after them, a typical beat later. */
internal fun beatEdgesOf(beatSeconds: List<Double>) = beatSeconds + (beatSeconds.last() + beatPeriodOf(beatSeconds))

/** The median step between [beatSeconds]. */
internal fun beatPeriodOf(beatSeconds: List<Double>) =
    beatSeconds.zipWithNext { before, after -> after - before }.sorted().let { it.getOrNull(it.size / 2) ?: 0.0 }

/**
 * The mean of these frames, laid along [timeline], between each of [edges] and the next, at least one frame each.
 * Frames past either end of the recording read as its first or last.
 */
internal fun List<DoubleArray>.averagedBetween(edges: List<Double>, timeline: FrameTimeline): List<DoubleArray> {
    if (isEmpty()) return List(edges.size - 1) { DoubleArray(0) }
    val frames = edges.map { timeline.frameAt(it).coerceIn(0, size - 1) }
    return frames.zipWithNext { from, to ->
        val span = subList(from, max(from + 1, to))
        DoubleArray(first().size) { index -> span.sumOf { it[index] } / span.size }
    }
}
