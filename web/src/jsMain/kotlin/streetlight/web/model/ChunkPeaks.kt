package streetlight.web.model

import kotlin.math.max
import kotlin.math.min

/** The low and high peak of each chunk of a capture in progress, across its channels, added as chunks arrive. */
class ChunkPeaks(val sampleRate: Int) {
    private var values = FloatArray(INITIAL_CAPACITY * 2)

    var chunkCount = 0
        private set

    val durationSeconds get() = chunkCount.toDouble() * CHUNK_FRAMES / sampleRate

    /** Adds the peaks of [chunk]. */
    fun add(chunk: AudioChunk) {
        if (chunkCount * 2 == values.size) values = values.copyOf(values.size * 2)
        var low = 0f
        var high = 0f
        chunk.forEach { samples ->
            for (frame in samples.indices) {
                low = min(low, samples[frame])
                high = max(high, samples[frame])
            }
        }
        values[chunkCount * 2] = low
        values[chunkCount * 2 + 1] = high
        chunkCount++
    }

    fun readLow(chunk: Int) = values[chunk * 2]
    fun readHigh(chunk: Int) = values[chunk * 2 + 1]
}

/** The frames in each chunk a capture delivers, the render quantum of Web Audio. */
const val CHUNK_FRAMES = 128

private const val INITIAL_CAPACITY = 4096
