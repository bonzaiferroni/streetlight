package streetlight.model.music.analysis

import kotlinx.serialization.Serializable

/**
 * What an analysis of a reference clip found: its [keyGuesses] and [tempoGuesses], each most certain first, its
 * [beatGrid] at the likeliest tempo, or `null` when none was tracked, the [sections] heard on that grid, the [chords]
 * heard on each of its beats, the [melody] of its leading voice, and its [bass] line.
 */
@Serializable
data class ListenAnalysis(
    val keyGuesses: List<KeyGuess>,
    val tempoGuesses: List<TempoGuess>,
    val beatGrid: BeatGrid? = null,
    val sections: List<ClipSection> = emptyList(),
    val chords: List<HeardChord> = emptyList(),
    val melody: List<HeardNote> = emptyList(),
    val bass: List<HeardNote> = emptyList(),
)
