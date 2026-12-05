package streetlight.model.music.analysis

import kotlin.math.abs
import kotlin.math.ln

/**
 * The bass line on [grid], read from [notes] per half beat: of the notes from [LOWEST_BASS] to [HIGHEST_BASS], the
 * path that gathers the most activation, those on the root of the beat's chord in [chords] favored, less [JUMP_COST]
 * for each semitone it moves. A run of half beats on one note is one note.
 */
fun heardBassOf(grid: BeatGrid, notes: NoteActivations, chords: List<HeardChord>): List<HeardNote> {
    if (grid.beatSeconds.size < 2 || notes.frames.isEmpty()) return emptyList()
    val beatEdges = beatEdgesOf(grid.beatSeconds)
    val halfEdges = beatEdges.zipWithNext { start, end -> listOf(start, (start + end) / 2) }.flatten() + beatEdges.last()
    val first = NoteActivations.NOTES.indexOf(LOWEST_BASS)
    val bassNotes = LOWEST_BASS..HIGHEST_BASS
    val windows = notes.frames.averagedBetween(halfEdges, notes.timeline)
    val emissions = windows.mapIndexed { half, window ->
        val activations = DoubleArray(bassNotes.count()) { window[first + it] }
        val loudest = activations.max().takeIf { it > 0 } ?: 1.0
        val root = chords.getOrNull(half / 2)?.root?.value
        DoubleArray(activations.size) { index ->
            ln(activations[index] / loudest + LOG_FLOOR) + if ((LOWEST_BASS + index) % PITCH_CLASSES == root) ROOT_BONUS else 0.0
        }
    }
    val path = steadiestPathOf(emissions)
    val heard = mutableListOf<HeardNote>()
    var runStart = 0
    for (half in 1..path.size) {
        if (half < path.size && path[half] == path[runStart]) continue
        heard.add(HeardNote(runStart, half - runStart, LOWEST_BASS + path[runStart]))
        runStart = half
    }
    return heard
}

/** The note in each half beat of the path through [emissions] that gathers the most, less [JUMP_COST] a semitone. */
private fun steadiestPathOf(emissions: List<DoubleArray>): IntArray {
    if (emissions.isEmpty()) return IntArray(0)
    val size = emissions.first().size
    var scores = emissions.first()
    val previous = Array(emissions.size) { IntArray(size) }
    for (half in 1 until emissions.size) {
        val before = scores
        scores = DoubleArray(size) { note ->
            val from = (0 until size).maxBy { before[it] - JUMP_COST * abs(it - note) }
            previous[half][note] = from
            before[from] - JUMP_COST * abs(from - note) + emissions[half][note]
        }
    }
    val path = IntArray(emissions.size)
    path[path.size - 1] = scores.indices.maxBy { scores[it] }
    for (half in path.size - 1 downTo 1) path[half - 1] = previous[half][path[half]]
    return path
}

// E2 through G3: a guitar's bass, and a bass guitar's line an octave up where it sounds below
private const val LOWEST_BASS = 40
private const val HIGHEST_BASS = 55
private const val LOG_FLOOR = 1e-3
private const val ROOT_BONUS = 1.0
private const val JUMP_COST = 0.05
