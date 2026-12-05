package streetlight.model.music.analysis

import kotlin.math.ln

/**
 * The likeliest path of states through [logEmissions], each frame's log likelihood of each state, where a state stays
 * from one frame to the next with probability [stay] and moves to each other state with an even share of the rest.
 */
internal fun viterbiPathOf(logEmissions: List<DoubleArray>, stay: Double): IntArray {
    if (logEmissions.isEmpty()) return IntArray(0)
    val states = logEmissions.first().size
    val stayCost = ln(stay)
    val moveCost = ln((1 - stay) / (states - 1))
    var scores = logEmissions.first().copyOf()
    val previous = Array(logEmissions.size) { IntArray(states) }
    for (frame in 1 until logEmissions.size) {
        val best = scores.indices.maxBy { scores[it] }
        val emissions = logEmissions[frame]
        scores = DoubleArray(states) { state ->
            val fromSelf = scores[state] + stayCost
            val fromBest = scores[best] + moveCost
            previous[frame][state] = if (fromSelf >= fromBest) state else best
            maxOf(fromSelf, fromBest) + emissions[state]
        }
    }
    val path = IntArray(logEmissions.size)
    path[path.size - 1] = scores.indices.maxBy { scores[it] }
    for (frame in path.size - 1 downTo 1) path[frame - 1] = previous[frame][path[frame]]
    return path
}
