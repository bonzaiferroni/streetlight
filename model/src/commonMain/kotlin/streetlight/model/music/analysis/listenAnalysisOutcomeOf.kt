package streetlight.model.music.analysis

import kampfire.model.Ok
import kampfire.model.Outcome
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

/** The version of the listen analysis, raised with each build the studio takes on, so its analyses can be compared. */
const val LISTEN_BUILD = 1

/**
 * The [ListenAnalysis] of [samples] at [sampleRate], listening for the tracks [expected], or [ListenProblem.noMusic]
 * when they hold no music. It reads from where the music starts: notes and onsets, then key and tempo, then beats and
 * sections, then chords, the bass on them, the voice read around the bass, and the drums, its beats timed from the
 * start of the recording. A stage a later one leans on runs unexpected, its finding left out. [onStep] hears each step
 * as it ends, with the analysis so far. The analysis carries the [LISTEN_BUILD] and the seconds it took.
 */
fun listenAnalysisOutcomeOf(
    samples: FloatArray,
    sampleRate: Int,
    expected: ExpectedTracks,
    onStep: (ListenProgress) -> Unit = {},
): Outcome<ListenAnalysis> {
    val mark = TimeSource.Monotonic.markNow()
    val startSeconds = musicStartOf(samples, sampleRate) ?: return ListenProblem.noMusic
    val analysis = listenAnalysisOf(samples.copyOfRange((startSeconds * sampleRate).toInt(), samples.size), sampleRate,
        expected) { progress -> onStep(progress.copy(analysis = progress.analysis.delayedBy(startSeconds))) }
    val seconds = mark.elapsedNow().toDouble(DurationUnit.SECONDS)
    return Ok(analysis.delayedBy(startSeconds).copy(build = LISTEN_BUILD, analysisSeconds = seconds))
}

/** The analysis of the music of [samples], as [listenAnalysisOutcomeOf] reads it, its beats timed from their start. */
private fun listenAnalysisOf(
    samples: FloatArray,
    sampleRate: Int,
    expected: ExpectedTracks,
    onStep: (ListenProgress) -> Unit,
): ListenAnalysis {
    var found = ListenAnalysis(keyGuesses = emptyList(), tempoGuesses = emptyList())
    fun report(step: ListenStep, change: (ListenAnalysis) -> ListenAnalysis) {
        found = change(found)
        onStep(ListenProgress(step, found))
    }

    val notes = noteActivationsOf(samples, sampleRate)
    val keyGuesses = keyGuessesOf(recognizedChromaOf(notes))
    report(ListenStep.Key) { it.copy(keyGuesses = keyGuesses) }
    val curve = onsetCurveOf(samples, sampleRate)
    val tempoGuesses = tempoGuessesOf(curve)
    val grid = tempoGuesses.firstOrNull()?.let { beatGridOf(curve, notes, it) }
    report(ListenStep.Tempo) { it.copy(tempoGuesses = tempoGuesses, beatGrid = grid) }
    if (grid == null) return found
    val sections = clipSectionsOf(grid, beatFeaturesOf(grid, notes, timbreOf(samples, sampleRate)))
    report(ListenStep.Sections) { it.copy(sections = sections) }
    val needsBass = expected.bass || expected.melody
    val chords = if (expected.chords || needsBass) beatChordsOf(grid, notes, sections, keyGuesses.first().key) else emptyList()
    if (expected.chords) report(ListenStep.Chords) { it.copy(chords = chords) }
    val bass = if (needsBass) bassLineOf(samples, sampleRate, grid, notes, chords) else emptyList()
    if (expected.bass) report(ListenStep.Bass) { it.copy(bass = bass) }
    if (expected.melody) {
        val melody = heardNotesOf(melodyLineOf(samples, sampleRate, bass.soundingOn(grid)), grid)
        report(ListenStep.Melody) { it.copy(melody = melody) }
    }
    if (expected.drums) {
        val grooves = heardGroovesOf(drumHitsOf(samples, sampleRate), grid, sections)
        report(ListenStep.Drums) { it.copy(grooves = grooves) }
    }
    return found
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

/** This analysis with its beats [seconds] later, as heard in a recording that starts that much sooner. */
private fun ListenAnalysis.delayedBy(seconds: Double) =
    copy(beatGrid = beatGrid?.let { grid -> grid.copy(beatSeconds = grid.beatSeconds.map { it + seconds }) })
