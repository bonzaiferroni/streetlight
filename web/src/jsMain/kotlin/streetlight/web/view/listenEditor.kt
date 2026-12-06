package streetlight.web.view

import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.checkBox
import koala.dom.component.column
import koala.dom.component.row
import koala.dom.component.textBlock
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.model.IconAction
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.ChordQuality
import streetlight.model.music.ClipId
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ClipSection
import streetlight.model.music.analysis.HeardChord
import streetlight.model.music.analysis.HeardGroove
import streetlight.model.music.analysis.HeardNote
import streetlight.model.music.analysis.KeyGuess
import streetlight.model.music.analysis.TempoGuess
import streetlight.web.dom.component.confirmPopover
import streetlight.web.dom.layout.actionCard
import streetlight.web.dom.layout.actionRow
import streetlight.web.model.ListenPhase
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.MusicHost
import streetlight.web.model.TONIC_NAMES
import streetlight.web.model.getListenEditor
import streetlight.web.utility.toDurationText
import kotlin.math.roundToInt
import kotlin.uuid.Uuid

/**
 * Renders the reference clip [clipId], or one yet to record when `null`, in a card that releases the focus with
 * [setFocus]: a button that records a clip, one that plays it, one that plays it with a click on each beat its analysis
 * tracked, one that analyzes it, one that exports it, a box for each track the user expects it to hold, for the
 * analysis to listen for, the likeliest keys and tempos its analysis found, each applied to the music by its icon, and
 * the sections it heard with the chords of their bars, each played from its start by a click, the melody, bass line
 * and drums it heard, a button that applies them to the music, and one that exports them.
 */
context(host: MusicHost)
fun ViewScope.listenEditor(clipId: ClipId?, setFocus: (MusicEditorFocus?) -> Unit) {
    val model = app.getListenEditor(contentScope, host, clipId)
    actionCard(
        label = "Reference Clip",
        level = HeadingLevel.H3,
        onBack = { setFocus(null) },
    ) {
        flowBlock(model.listener.phaseState) { phase ->
            row(AlignItemsCenter) {
                val recordLabel = when (phase) {
                    ListenPhase.Recording -> "Stop"
                    ListenPhase.Saving -> "Saving"
                    else -> "Record"
                }
                button(recordLabel, { model.listener.toggleRecording() })
                flowBlock(model.listener.isPlayingState) { isPlaying ->
                    row(AlignItemsCenter) {
                        button(if (isPlaying) "Stop" else "Play", { model.listener.togglePlayback() })
                        flowBlock(model.listener.beatGridState) { grid ->
                            if (grid != null && !isPlaying) button("Clicks", { model.listener.togglePlayback(withClicks = true) })
                        }
                    }
                }
                button(if (phase == ListenPhase.Analyzing) "Analyzing" else "Analyze", { model.listener.analyze() })
                button("Export", { model.export() })
            }
        }
        row(Gap(2)) {
            checkBox(model.listener.isChordsState, "Chords")
            checkBox(model.listener.isMelodyState, "Melody")
            checkBox(model.listener.isBassState, "Bass")
            checkBox(model.listener.isDrumsState, "Drums")
        }
        flowBlock(model.listener.keyGuessesState) { guesses ->
            if (guesses.isEmpty()) return@flowBlock
            column(Gap(1)) {
                textBlock("Key", modify(TextSmall, InkDimFg))
                guesses.take(SHOWN_GUESSES).forEach { guess -> guessRow(guess.label, guess.certainty) { model.apply(guess) } }
            }
        }
        flowBlock(model.listener.tempoGuessesState) { guesses ->
            if (guesses.isEmpty()) return@flowBlock
            column(Gap(1)) {
                textBlock("Tempo", modify(TextSmall, InkDimFg))
                guesses.take(SHOWN_GUESSES).forEach { guess -> guessRow(guess.label, guess.certainty) { model.apply(guess) } }
            }
        }
        flowBlock(model.listener.sectionsState) { sections ->
            val grid = model.listener.beatGridState.now
            if (sections.isEmpty() || grid == null) return@flowBlock
            val chords = model.listener.chordsState.now
            column(Gap(1)) {
                textBlock("Sections", modify(TextSmall, InkDimFg))
                sections.forEach { section ->
                    actionRow(section.labelOn(grid), { model.listener.play(section) }, subtitle = section.chartOf(chords, grid))
                }
                val applyId = Id(Uuid.random().toString())
                confirmPopover(applyId, "Replace the music's sections and arrangement, and add the heard tracks?", "Apply") {
                    model.applyToMusic()
                }
                flowBlock(model.listener.melodyState) { melody ->
                    if (melody.isNotEmpty()) textBlock("Melody · ${melody.summary}", modify(TextSmall, InkDimFg))
                }
                flowBlock(model.listener.bassState) { bass ->
                    if (bass.isNotEmpty()) textBlock("Bass · ${bass.summary}", modify(TextSmall, InkDimFg))
                }
                flowBlock(model.listener.groovesState) { grooves ->
                    if (grooves.isEmpty()) return@flowBlock
                    textBlock("Drums · ${grooves.count { it.isHeard }} of ${grooves.size} sections", modify(TextSmall, InkDimFg))
                }
                row(Gap(1)) {
                    button("Apply to Music", block = { setPopoverTarget(applyId, true) })
                    button("Export Analysis", { model.exportAnalysis() })
                }
            }
        }
    }
}

/** A row showing a guess as [label] with its [certainty], and an icon that applies it with [onApply]. */
private fun ViewScope.guessRow(label: String, certainty: Double, onApply: () -> Unit) = actionRow(
    "$label · ${(certainty * 100).toInt()}%",
    icons = listOf(IconAction(SvgFile.Check.small, "Apply") { onApply() }),
)

private val KeyGuess.label get() = "${TONIC_NAMES[key.tonic.value]} ${key.mode.name}"

/** The section's letter, the time it starts on [grid] and the bars it lasts, as `Section B · 0:13.6 · 15 bars`. */
private fun ClipSection.labelOn(grid: BeatGrid): String {
    val bars = (endBeat - startBeat + grid.time.beats - 1) / grid.time.beats
    return "Section $letter · ${grid.beatSeconds[startBeat].toDurationText()} · $bars ${if (bars == 1) "bar" else "bars"}"
}

/**
 * The bars of the section as heard in [chords] on [grid], a bar's chords in order joined by `/`, as `F | G/Em | C`,
 * or `null` before chords are heard.
 */
private fun ClipSection.chartOf(chords: List<HeardChord>, grid: BeatGrid): String? {
    if (chords.size < endBeat) return null
    return (startBeat until endBeat step grid.time.beats).joinToString(" | ") { barStart ->
        chords.subList(barStart, minOf(barStart + grid.time.beats, endBeat)).map { it.name }.distinct().joinToString("/")
    }
}

/** How many notes these are and the range they span, as `214 notes · E3–A4`. */
private val List<HeardNote>.summary get() =
    "$size ${if (size == 1) "note" else "notes"} · ${minOf { it.midi }.noteName}–${maxOf { it.midi }.noteName}"

/** This midi number as a note name with its octave, middle C being C4. */
private val Int.noteName get() = TONIC_NAMES[mod(12)] + (this / 12 - 1)

/** Whether any drum is struck in the groove. */
private val HeardGroove.isHeard get() = kick.isNotEmpty() || snare.isNotEmpty() || hiHat.isNotEmpty()

private val HeardChord.name get() = TONIC_NAMES[root.value] + if (quality == ChordQuality.Minor) "m" else ""

private val TempoGuess.label get() = "${bpm.roundToInt()} bpm in ${time.beats}/${time.beatUnit}"

private const val SHOWN_GUESSES = 3
