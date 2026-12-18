package streetlight.web.view

import streetlight.model.music.Mode
import streetlight.model.music.analysis.HeardNote
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.TempoGuess
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.ListenStep
import streetlight.web.model.TONIC_NAMES
import kotlin.math.roundToInt

/**
 * What this analysis heard at [step], as a line to show beside it: `C major`, `106 bpm in 4/4`,
 * `6 sections: Intro, Verse 1, Chorus 1, Verse 2, Chorus 2, Outro`, `5 chords`, `332 notes, C3–C#6` or `in 1 of 6 sections`, or `null` when it heard nothing.
 */
fun ListenAnalysis.heardText(step: ListenStep): String? = when (step) {
    ListenStep.Key -> keyGuesses.firstOrNull()?.heardText()
    ListenStep.Tempo -> tempoGuesses.firstOrNull()?.heardText()
    ListenStep.Sections -> sections.takeIf { it.isNotEmpty() }
        ?.let { "${it.size} ${plural(it.size, "section")}: ${it.joinToString(", ") { section -> section.name }}" }
    ListenStep.Chords -> chords.map { it.root to it.quality }.distinct().size.takeIf { it > 0 }
        ?.let { "$it ${plural(it, "chord")}" }
    ListenStep.Bass -> bass.notesText()
    ListenStep.Melody -> melody.notesText()
    ListenStep.Drums -> grooves.count { it.kick.isNotEmpty() || it.snare.isNotEmpty() || it.hiHat.isNotEmpty() }
        .takeIf { it > 0 }?.let { "in $it of ${grooves.size} ${plural(grooves.size, "section")}" }
}

/** The key this guess proposes, as `C major`. */
fun KeyGuess.heardText() = "${TONIC_NAMES[key.tonic.value]} ${key.mode.text}"

/** The tempo and meter this guess proposes, as `106 bpm in 4/4`. */
fun TempoGuess.heardText() = "${bpm.roundToInt()} bpm in ${meter.beats}/${meter.beatUnit}"

/** How many these notes are and the range they span, as `332 notes, C3–C#6`, or `null` when there are none. */
private fun List<HeardNote>.notesText() = takeIf { it.isNotEmpty() }
    ?.let { "$size ${plural(size, "note")}, ${minOf { it.midi }.pitchText}–${maxOf { it.midi }.pitchText}" }

/** This midi number as a note name with its octave, middle C being C4. */
private val Int.pitchText get() = TONIC_NAMES[mod(12)] + (this / 12 - 1)

private val Mode.text get() = name.lowercase()

private fun plural(count: Int, word: String) = if (count == 1) word else "${word}s"
