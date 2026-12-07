package streetlight.model.music.analysis

import kotlinx.serialization.Serializable

/**
 * What an analysis of a reference clip found: its [keyGuesses] and [tempoGuesses], each most certain first, its
 * [beatGrid] at the likeliest tempo, or `null` when none was tracked, the [sections] heard on that grid, the [chords]
 * heard on each of its beats, the [melody] of its leading voice, its [bass] line, and the [grooves] of its drums, one
 * for each section; a track not expected is left empty. [heardFor] holds the tracks it listened for, [build] the
 * [LISTEN_BUILD] that worked it out, 0 before builds were numbered, and [analysisSeconds] how long it took.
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
    val grooves: List<HeardGroove> = emptyList(),
    val heardFor: ExpectedTracks = ExpectedTracks(),
    val build: Int = 0,
    val analysisSeconds: Double? = null,
)

/** Whether this analysis listened for each track of [expected]. */
fun ListenAnalysis.listenedFor(expected: ExpectedTracks) = with(expected) {
    (!chords || heardFor.chords) && (!melody || heardFor.melody) && (!bass || heardFor.bass) && (!drums || heardFor.drums)
}

/** The tracks a user expects a reference clip to hold, and so the ones its analysis listens for. */
@Serializable
data class ExpectedTracks(
    val chords: Boolean = true,
    val melody: Boolean = true,
    val bass: Boolean = true,
    val drums: Boolean = true,
)
