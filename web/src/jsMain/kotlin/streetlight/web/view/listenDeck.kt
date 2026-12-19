package streetlight.web.view

import kampfire.model.storeOf
import kampfire.model.tapOf
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.OrbSize
import koala.dom.component.button
import koala.dom.component.checkChip
import koala.dom.component.column
import koala.dom.component.icon
import koala.dom.component.orbButton
import koala.dom.component.row
import koala.dom.component.textBlock
import koala.dom.launchEffect
import koala.dom.layout.flowBlock
import koala.layout.WizardStyle
import koala.modifier.*
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenStep
import streetlight.web.model.ListenPhase
import streetlight.web.model.Listener
import streetlight.web.utility.pickFile
import kotlin.math.roundToInt

/** The tracks the analysis listens for, each a chip the user turns on or off, locked while it runs. */
internal fun ViewScope.listenFor(listener: Listener) = row(modify(AlignItemsCenter, Gap(1), FlexWrap)) {
    val isOpen = listener.isAnalyzingState.tapOf { !it }
    textBlock("Listen for", modify(TextSmall, InkDimFg))
    checkChip(listener.isChordsState, "Chords", isOpen)
    checkChip(listener.isMelodyState, "Melody", isOpen)
    checkChip(listener.isBassState, "Bass", isOpen)
    checkChip(listener.isDrumsState, "Drums", isOpen)
}

/**
 * The deck of the recording in [phase]: the mic with a way to import audio instead, the recording growing beside the
 * stop button, or the recording beside its play button with its length, over what each step of an analysis under way
 * finds.
 */
internal fun ViewScope.listenDeck(listener: Listener, phase: ListenPhase) {
    when (phase) {
        ListenPhase.Idle, ListenPhase.Blocked -> column(modify(ListenDeckStyle.Deck, ListenDeckStyle.Idle)) {
            orbButton(SvgFile.Microphone.large, "Record", listener::toggleRecording)
            val pickAudio = { pickFile(AUDIO_ACCEPT, listener::importRecording) }
            button("Import audio", pickAudio, Secondary, flair = SvgFile.FileImport)
        }
        ListenPhase.Recording -> row(ListenDeckStyle.Row) {
            val level = storeOf(0f)
            val seconds = storeOf(0.0)
            orbButton(SvgFile.PlayerStop.large, "Stop", listener::toggleRecording, OrbSize.Small, level)
            liveWave(listener::livePeaks, { level.set(it) }, { seconds.set(it) })
            val time = textBlock("0:00", ListenDeckStyle.Time)
            launchEffect("listenDeck > time") { seconds.flow.collect { time.textContent = it.timeText } }
        }
        ListenPhase.Recorded -> flowBlock(listener.isAnalyzingState) { isAnalyzing ->
            column(ListenDeckStyle.Deck) {
                flowBlock(listener.waveState) { wave ->
                    if (wave == null) return@flowBlock
                    row(ListenDeckStyle.Row) {
                        if (isAnalyzing) orbButton(SvgFile.PlayerPlay.large, "Play", null, OrbSize.Small)
                        else flowBlock(listener.isPlayingState) { isPlaying ->
                            val svg = if (isPlaying) SvgFile.PlayerPause.large else SvgFile.PlayerPlay.large
                            orbButton(svg, if (isPlaying) "Pause" else "Play", { listener.togglePlayback() }, OrbSize.Small)
                        }
                        recordedWave(wave, listener::playheadSeconds, { listener.play(it) })
                        textBlock(wave.durationSeconds.timeText, ListenDeckStyle.Time)
                    }
                }
                if (isAnalyzing) findingsList(listener)
                else button("Record again", listener::clearRecording, Secondary, flair = SvgFile.Refresh)
            }
        }
    }
}

/** A line for each step the analysis takes, checked with what it heard once found, the next one spinning. */
internal fun ViewScope.findingsList(listener: Listener) = flowBlock(listener.progressState) { progress ->
    val expected = listener.expectedTracksState.now
    val steps = ListenStep.entries.filter { it.isExpectedIn(expected) }
    val next = steps.firstOrNull { progress == null || it.ordinal > progress.step.ordinal }
    column(ListenDeckStyle.Findings) {
        steps.forEach { step ->
            val isFound = progress != null && step.ordinal <= progress.step.ordinal
            row(modify(
                ListenDeckStyle.Finding,
                ListenDeckStyle.Found.takeIf { isFound },
                ListenDeckStyle.Listening.takeIf { step == next },
                unfold(heardKey(step)),
            )) {
                row(ListenDeckStyle.Mark) {
                    if (isFound) icon(SvgFile.Check.small, SmallIconHeight)
                    else if (step == next) row(WizardStyle.Spinner) { }
                }
                textBlock(step.name)
                textBlock(if (isFound) progress?.analysis?.heardText(step) ?: "none heard" else "", ListenDeckStyle.Heard)
            }
        }
    }
}

/** Whether the analysis takes this step for the tracks [expected]. */
private fun ListenStep.isExpectedIn(expected: ExpectedTracks) = when (this) {
    ListenStep.Key, ListenStep.Tempo, ListenStep.Sections -> true
    ListenStep.Chords -> expected.chords
    ListenStep.Bass -> expected.bass
    ListenStep.Melody -> expected.melody
    ListenStep.Drums -> expected.drums
}

/** The key that pairs a step's line in the analysis with its card in the review. */
internal fun heardKey(step: ListenStep) = "heard-${step.name.lowercase()}"

/** These seconds as minutes and seconds, as `2:53`. */
private val Double.timeText get() = roundToInt().let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }

private const val AUDIO_ACCEPT = "audio/*"
