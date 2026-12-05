package streetlight.model.music.analysis

import kotlinx.serialization.Serializable

/** What an analysis of a reference clip found: its [keyGuesses] and [tempoGuesses], each most certain first. */
@Serializable
data class ListenAnalysis(
    val keyGuesses: List<KeyGuess>,
    val tempoGuesses: List<TempoGuess>,
)
