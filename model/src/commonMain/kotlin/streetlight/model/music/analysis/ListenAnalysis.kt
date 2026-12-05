package streetlight.model.music.analysis

import kotlinx.serialization.Serializable

/**
 * What an analysis of a reference clip found: its [keyGuesses] and [tempoGuesses], each most certain first, its
 * [beatGrid] at the likeliest tempo, or `null` when none was tracked, and the [sections] heard on that grid.
 */
@Serializable
data class ListenAnalysis(
    val keyGuesses: List<KeyGuess>,
    val tempoGuesses: List<TempoGuess>,
    val beatGrid: BeatGrid? = null,
    val sections: List<ClipSection> = emptyList(),
)
