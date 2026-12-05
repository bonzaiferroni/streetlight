package streetlight.model.music.analysis

/**
 * The [ListenAnalysis] of [samples] at [sampleRate], listening for the tracks [expected]: notes and onsets, then key and
 * tempo, then beats and sections, then chords, the bass on them, the voice read around the bass, and the drums. A stage
 * a later one leans on runs unexpected, its finding left out.
 */
fun listenAnalysisOf(samples: FloatArray, sampleRate: Int, expected: ExpectedTracks): ListenAnalysis {
    val notes = noteActivationsOf(samples, sampleRate)
    val keyGuesses = keyGuessesOf(recognizedChromaOf(notes))
    val curve = onsetCurveOf(samples, sampleRate)
    val tempoGuesses = tempoGuessesOf(curve)
    val grid = tempoGuesses.firstOrNull()?.let { beatGridOf(curve, notes, it) }
        ?: return ListenAnalysis(keyGuesses, tempoGuesses)
    val sections = clipSectionsOf(grid, beatFeaturesOf(grid, notes, timbreOf(samples, sampleRate)))
    val needsBass = expected.bass || expected.melody
    val chords = if (expected.chords || needsBass) beatChordsOf(grid, notes, sections, keyGuesses.first().key) else emptyList()
    val bass = if (needsBass) bassLineOf(samples, sampleRate, grid, notes, chords) else emptyList()
    val melody = if (expected.melody) heardNotesOf(melodyLineOf(samples, sampleRate, bass.soundingOn(grid)), grid) else emptyList()
    val grooves = if (expected.drums) heardGroovesOf(drumHitsOf(samples, sampleRate), grid, sections) else emptyList()
    return ListenAnalysis(
        keyGuesses = keyGuesses,
        tempoGuesses = tempoGuesses,
        beatGrid = grid,
        sections = sections,
        chords = if (expected.chords) chords else emptyList(),
        melody = melody,
        bass = if (expected.bass) bass else emptyList(),
        grooves = grooves,
    )
}

/** The bass line of [samples] at [sampleRate] on [grid], read from [notes], or a bass guitar's own when one sounds. */
private fun bassLineOf(
    samples: FloatArray,
    sampleRate: Int,
    grid: BeatGrid,
    notes: NoteActivations,
    chords: List<HeardChord>,
): List<HeardNote> {
    val plucks = onsetCurveOf(samples, sampleRate, BASS_ONSET_HERTZ).onsetSeconds()
    val bassNotes = if (soundsBelowGuitar(samples, sampleRate)) noteActivationsOf(samples, sampleRate, NoteReach.Bass) else notes
    return heardBassOf(grid, bassNotes, chords, plucks)
}
