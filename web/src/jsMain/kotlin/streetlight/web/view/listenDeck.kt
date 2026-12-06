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
import kotlin.math.roundToInt

/** The tracks the hearing listens for, each a chip the user turns on or off, locked while it hears. */
internal fun ViewScope.listenFor(listener: Listener) = row(modify(AlignItemsCenter, Gap(1), FlexWrap, transition("listen-for"))) {
    val isOpen = listener.phaseState.tapOf { it != ListenPhase.Hearing }
    textBlock("Listen for", modify(TextSmall, InkDimFg))
    checkChip(listener.isChordsState, "Chords", isOpen)
    checkChip(listener.isMelodyState, "Melody", isOpen)
    checkChip(listener.isBassState, "Bass", isOpen)
    checkChip(listener.isDrumsState, "Drums", isOpen)
}

/**
 * The deck of the take in [phase]: the mic alone, the take growing beside the stop button, or the take beside its play
 * button with its length. The button, the wave and the length keep their names across phases, so each becomes the next.
 */
internal fun ViewScope.listenDeck(listener: Listener, phase: ListenPhase) {
    when (phase) {
        ListenPhase.Idle, ListenPhase.Blocked -> column(modify(ListenDeckStyle.Deck, ListenDeckStyle.Idle)) {
            orbButton(SvgFile.Microphone.large, listener::toggleRecording, mod = transition(ORB_KEY))
        }
        ListenPhase.Recording -> row(ListenDeckStyle.Row) {
            val level = storeOf(0f)
            val seconds = storeOf(0.0)
            orbButton(SvgFile.PlayerStop.large, listener::toggleRecording, OrbSize.Small, level, transition(ORB_KEY))
            liveWave(listener::livePeaks, { level.set(it) }, { seconds.set(it) }).modify(transition(WAVE_KEY))
            val time = textBlock("0:00", modify(ListenDeckStyle.Time, transition(TIME_KEY)))
            launchEffect("listenDeck > time") { seconds.flow.collect { time.textContent = it.timeText } }
        }
        ListenPhase.Recorded, ListenPhase.Heard, ListenPhase.Hearing -> column(ListenDeckStyle.Deck) {
            val isHearing = phase == ListenPhase.Hearing
            flowBlock(listener.waveState) { take ->
                if (take == null) return@flowBlock
                row(ListenDeckStyle.Row) {
                    if (isHearing) orbButton(SvgFile.PlayerPlay.large, null, OrbSize.Small, mod = transition(ORB_KEY))
                    else flowBlock(listener.isPlayingState) { isPlaying ->
                        val svg = if (isPlaying) SvgFile.PlayerPause.large else SvgFile.PlayerPlay.large
                        orbButton(svg, { listener.togglePlayback() }, OrbSize.Small, mod = transition(ORB_KEY))
                    }
                    takeWave(take, listener::playheadSeconds, { listener.play(it) }).modify(transition(WAVE_KEY))
                    textBlock(take.durationSeconds.timeText, modify(ListenDeckStyle.Time, transition(TIME_KEY)))
                }
            }
            if (isHearing) findingsList(listener)
            else button("Record again", listener::recordAgain, Secondary, flair = SvgFile.Refresh)
        }
    }
}

/** A line for each step the hearing takes, checked with what it heard once heard, the next one spinning. */
internal fun ViewScope.findingsList(listener: Listener) = flowBlock(listener.progressState) { progress ->
    val expected = listener.listenClipState.now?.expectedTracks ?: ExpectedTracks()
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

/** Whether the hearing takes this step for the tracks [expected]. */
private fun ListenStep.isExpectedIn(expected: ExpectedTracks) = when (this) {
    ListenStep.Key, ListenStep.Tempo, ListenStep.Sections -> true
    ListenStep.Chords -> expected.chords
    ListenStep.Bass -> expected.bass
    ListenStep.Melody -> expected.melody
    ListenStep.Drums -> expected.drums
}

/** The key that pairs a step's line in the hearing with its card in the review. */
internal fun heardKey(step: ListenStep) = "heard-${step.name.lowercase()}"

/** These seconds as minutes and seconds, as `2:53`. */
private val Double.timeText get() = roundToInt().let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }

private const val ORB_KEY = "listen-orb"
private const val WAVE_KEY = "take-wave"
private const val TIME_KEY = "listen-time"
