package streetlight.model.music.analysis

/**
 * The [ListenAnalysis] of [samples] at [sampleRate], each stage hearing what the ones before it found: notes and
 * onsets, then key and tempo, then beats, sections and chords, then the bass, which the voice is read around. The
 * drums wait to be asked for, by [withDrumsOf].
 */
fun listenAnalysisOf(samples: FloatArray, sampleRate: Int): ListenAnalysis {
    val notes = noteActivationsOf(samples, sampleRate)
    val keyGuesses = keyGuessesOf(recognizedChromaOf(notes))
    val curve = onsetCurveOf(samples, sampleRate)
    val tempoGuesses = tempoGuessesOf(curve)
    val grid = tempoGuesses.firstOrNull()?.let { beatGridOf(curve, notes, it) }
        ?: return ListenAnalysis(keyGuesses, tempoGuesses)
    val sections = clipSectionsOf(grid, beatFeaturesOf(grid, notes, timbreOf(samples, sampleRate)))
    val chords = beatChordsOf(grid, notes, sections, keyGuesses.first().key)
    val plucks = onsetCurveOf(samples, sampleRate, BASS_ONSET_HERTZ).onsetSeconds()
    val bassNotes = if (soundsBelowGuitar(samples, sampleRate)) {
        noteActivationsOf(samples, sampleRate, NoteReach.Bass)
    } else notes
    val bass = heardBassOf(grid, bassNotes, chords, plucks)
    val melody = heardNotesOf(melodyLineOf(samples, sampleRate, bass.soundingOn(grid)), grid)
    return ListenAnalysis(keyGuesses, tempoGuesses, grid, sections, chords, melody, bass)
}

/** [analysis] of [samples] at [sampleRate] with the groove of its drums heard in each of its sections. */
fun withDrumsOf(analysis: ListenAnalysis, samples: FloatArray, sampleRate: Int): ListenAnalysis {
    val grid = analysis.beatGrid ?: return analysis
    return analysis.copy(grooves = heardGroovesOf(drumHitsOf(samples, sampleRate), grid, analysis.sections))
}
