package streetlight.model.music.analysis

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln

/**
 * The bass line on [grid], read from [notes] per half beat: of its notes from the lowest to [HIGHEST_BASS], the
 * path that gathers the most activation, those on the root of the beat's chord in [chords] favored, less [JUMP_COST]
 * for each semitone it moves. A run of half beats on one note is one note, unless one of [plucks], the onsets of the
 * recording's low end, falls within [PLUCK_REACH_SECONDS] of a half beat, where a note plucked again begins. A bass
 * guitar wants [notes] from [NoteReach.Bass], to be heard in its own octave.
 */
fun heardBassOf(
    grid: BeatGrid,
    notes: NoteActivations,
    chords: List<HeardChord>,
    plucks: List<Double>,
): List<HeardNote> {
    if (grid.beatSeconds.size < 2 || notes.frames.isEmpty()) return emptyList()
    val beatEdges = beatEdgesOf(grid.beatSeconds)
    val halfEdges = beatEdges.zipWithNext { start, end -> listOf(start, (start + end) / 2) }.flatten() + beatEdges.last()
    val lowest = notes.notes.first
    val bassNotes = lowest..HIGHEST_BASS
    val windows = notes.frames.averagedBetween(halfEdges, notes.timeline)
    val emissions = windows.mapIndexed { half, window ->
        val activations = DoubleArray(bassNotes.count()) { window[it] }
        val loudest = activations.max().takeIf { it > 0 } ?: 1.0
        val root = chords.getOrNull(half / 2)?.root?.value
        DoubleArray(activations.size) { index ->
            ln(activations[index] / loudest + LOG_FLOOR) + if ((lowest + index) % PITCH_CLASSES == root) ROOT_BONUS else 0.0
        }
    }
    val path = steadiestPathOf(emissions)
    val heard = mutableListOf<HeardNote>()
    var runStart = 0
    val isPlucked = { half: Int -> plucks.any { abs(it - halfEdges[half]) <= PLUCK_REACH_SECONDS } }
    for (half in 1..path.size) {
        if (half < path.size && path[half] == path[runStart] && !isPlucked(half)) continue
        heard.add(HeardNote(runStart, half - runStart, lowest + path[runStart]))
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

// G3, the top of a bass line
private const val HIGHEST_BASS = 55
private const val LOG_FLOOR = 1e-3
private const val ROOT_BONUS = 1.0
private const val JUMP_COST = 0.05
private const val PLUCK_REACH_SECONDS = 0.07

/** The frequency below which a recording's onsets are taken for a bass's plucks, as [heardBassOf] reads them. */
const val BASS_ONSET_HERTZ = 300.0

/** The midi note of these sounding at each moment on [grid], or `null` where none sounds. */
fun List<HeardNote>.soundingOn(grid: BeatGrid): (Double) -> Int? {
    val byHalfBeat = mutableMapOf<Int, Int>()
    for (note in this) for (half in note.startHalfBeat until note.startHalfBeat + note.halfBeats) byHalfBeat[half] = note.midi
    return { seconds -> byHalfBeat[floor(beatPositionOf(seconds, grid) * 2).toInt()] }
}
