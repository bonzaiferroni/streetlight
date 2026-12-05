package streetlight.model.music.analysis

import kotlin.math.roundToInt

/**
 * The pitch classes of the chords heard in [chromaFrames], frames [hopSeconds] apart, as a unit chroma: each second's
 * likeliest major or minor triad, counted as its three notes by that second's loudness. A key reads more surely from
 * the chords than from the notes, whose overtones lean toward the fifth above.
 */
fun recognizedChromaOf(chromaFrames: List<DoubleArray>, hopSeconds: Double): DoubleArray {
    val framesPerWindow = maxOf(1, (WINDOW_SECONDS / hopSeconds).roundToInt())
    val total = DoubleArray(PITCH_CLASSES)
    for (window in chromaFrames.chunked(framesPerWindow)) {
        val chroma = DoubleArray(PITCH_CLASSES) { pitchClass -> window.sumOf { it[pitchClass] } }
        val loudness = lengthOf(chroma)
        if (loudness == 0.0) continue
        val triad = TRIADS.maxBy { dotOf(it, chroma) }
        for (pitchClass in total.indices) total[pitchClass] += triad[pitchClass] * loudness
    }
    return unitOf(total)
}

/** Each major triad, then each minor, from C, as a unit chroma. */
private val TRIADS = listOf(intArrayOf(0, 4, 7), intArrayOf(0, 3, 7)).flatMap { intervals ->
    (0 until PITCH_CLASSES).map { root ->
        unitOf(DoubleArray(PITCH_CLASSES).also { chroma -> intervals.forEach { chroma[(root + it) % PITCH_CLASSES] = 1.0 } })
    }
}

private const val WINDOW_SECONDS = 1.0
