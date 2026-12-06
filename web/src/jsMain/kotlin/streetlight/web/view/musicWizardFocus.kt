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
import koala.dom.component.textField
import koala.dom.launchEffect
import koala.dom.layout.flowBlock
import koala.dom.layout.wizardAsk
import koala.dom.layout.wizardCard
import koala.dom.layout.wizardFoot
import koala.layout.WizardStyle
import koala.model.MenuAction
import koala.modifier.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import streetlight.model.music.MusicSheet
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenStep
import streetlight.model.ui.MusicEditorRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.model.ui.MusicWizardRoute
import streetlight.web.model.ListenPhase
import streetlight.web.model.Listener
import streetlight.web.model.MusicWizard
import streetlight.web.model.MusicWizardStage
import streetlight.web.model.getMusicWizard
import streetlight.web.model.portal
import kotlin.math.roundToInt

/** Renders the wizard that makes a music from a take of it, on the music of [initialSheet], or one yet to name. */
fun ViewScope.musicWizardFocus(initialSheet: MusicSheet?) {
    val model = app.getMusicWizard(contentScope, initialSheet)
    context(model) {
        wizardCard(
            stage = model.stageState,
            title = model.titleState,
            untitled = "New song",
            onStage = model::setStage,
            onClose = { portal.go(MusicStudioIndexRoute) },
            isLocked = model.isWorkingState,
            mod = modify(transition(WIZARD_KEY), Presto.Card),
        ) { stage ->
            when (stage) {
                MusicWizardStage.Name -> nameStage()
                MusicWizardStage.Listen -> listenStage()
                MusicWizardStage.Review -> reviewStage()
            }
        }
    }
}

/** Renders the stage that asks the music's name, which rises into the wizard's title once given. */
context(model: MusicWizard)
private fun ViewScope.nameStage() {
    val submit = {
        contentScope.launch { model.submitName()?.let { portal.go(MusicWizardRoute(it)) } }
        Unit
    }
    wizardAsk("What's the song called?", "You can change it later.")
    textField(model.nameState, placeholder = "Song title", textMod = WizardStyle.Answer, onEnterSubmit = submit)
    wizardFoot(next = MenuAction("Next", onClick = submit))
}

/**
 * Renders the stage that records the take and hears it, its question, deck and next step following the [TakePhase]:
 * the mic, then the take growing as it records, then the take to play back, then what each step of the hearing finds.
 */
context(model: MusicWizard)
private fun ViewScope.listenStage() {
    val listener = model.listener
    fun phaseNow() = takePhaseOf(
        listener.phaseState.now, listener.clipIdState.now != null, listener.micProblemState.now, model.isHeardAsExpectedState.now,
    )
    val phases = combine(
        listener.phaseState.flow, listener.clipIdState.flow, listener.micProblemState.flow, model.isHeardAsExpectedState.flow,
    ) { phase, clipId, micProblem, isHeard -> takePhaseOf(phase, clipId != null, micProblem, isHeard) }.distinctUntilChanged()
    flowBlock(phaseNow(), phases, modify(Transitioner)) { phase ->
        column(Gap(3)) {
            listenAsk(phase)
            listenFor(listener)
            listenDeck(listener, phase)
            listenFoot(listener, phase)
        }
    }
}

/** The question the listen stage asks in [phase], and its hint. */
private fun ViewScope.listenAsk(phase: TakePhase) = when (phase) {
    TakePhase.Idle -> wizardAsk(
        "Play it for me",
        "Play a recording near your mic, or perform it live. The whole song gives me the most to go on.",
    )
    TakePhase.Blocked -> wizardAsk("I can't hear you", "Your browser blocked the mic. Allow it for this site, then try again.")
    TakePhase.Recording -> wizardAsk("Listening", "Stop when the song ends.")
    TakePhase.Captured -> wizardAsk("Got it", "Play it back to check it, or record it again.")
    TakePhase.Hearing -> wizardAsk("Hearing it out", "This takes a few seconds.")
    TakePhase.Heard -> wizardAsk("Got it", "Change what I listen for and I'll hear it again.")
}

/** The tracks the hearing listens for, each a chip the user turns on or off, locked while it hears. */
private fun ViewScope.listenFor(listener: Listener) = row(modify(AlignItemsCenter, Gap(1), FlexWrap, transition("listen-for"))) {
    val isOpen = listener.phaseState.tapOf { it != ListenPhase.Analyzing }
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
private fun ViewScope.listenDeck(listener: Listener, phase: TakePhase) {
    when (phase) {
        TakePhase.Idle, TakePhase.Blocked -> column(modify(ListenDeckStyle.Deck, ListenDeckStyle.Idle)) {
            orbButton(SvgFile.Microphone.large, listener::toggleRecording, mod = transition(ORB_KEY))
        }
        TakePhase.Recording -> row(ListenDeckStyle.Row) {
            val level = storeOf(0f)
            val seconds = storeOf(0.0)
            orbButton(SvgFile.PlayerStop.large, listener::toggleRecording, OrbSize.Small, level, transition(ORB_KEY))
            liveWave(listener::livePeaks, { level.set(it) }, { seconds.set(it) }).modify(transition(WAVE_KEY))
            val time = textBlock("0:00", modify(ListenDeckStyle.Time, transition(TIME_KEY)))
            launchEffect("listenDeck > time") { seconds.flow.collect { time.textContent = it.timeText } }
        }
        TakePhase.Captured, TakePhase.Heard, TakePhase.Hearing -> column(ListenDeckStyle.Deck) {
            val isHearing = phase == TakePhase.Hearing
            flowBlock(listener.takeState) { take ->
                if (take == null) {
                    contentScope.launch { listener.readTake() }
                    return@flowBlock
                }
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
private fun ViewScope.findingsList(listener: Listener) = flowBlock(listener.progressState) { progress ->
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

/** The way on from the listen stage in [phase]: the next step it names, and back to the name while nothing runs. */
context(model: MusicWizard)
private fun ViewScope.listenFoot(listener: Listener, phase: TakePhase) {
    val back = MenuAction("Back") { model.setStage(MusicWizardStage.Name) }
    when (phase) {
        TakePhase.Idle, TakePhase.Blocked -> wizardFoot(MenuAction("Start listening") { listener.toggleRecording() }, back)
        TakePhase.Recording -> wizardFoot(MenuAction("Stop") { listener.toggleRecording() })
        TakePhase.Captured -> {
            val label = if (listener.listenClipState.now?.analysis == null) "Hear it" else "Hear it again"
            wizardFoot(MenuAction(label) { model.hear() }, back)
        }
        TakePhase.Hearing -> wizardFoot(MenuAction("Hearing it") { }, isBusy = true)
        TakePhase.Heard -> wizardFoot(MenuAction("Review") { model.setStage(MusicWizardStage.Review) }, back)
    }
}

/**
 * Renders the stage that reviews what the take was heard to hold: the key, with others to pick, the tempo, to check by
 * ear, the sections, to play one by one, and the tracks, to add or leave out, then builds the music from them.
 */
context(model: MusicWizard)
private fun ViewScope.reviewStage() {
    val listener = model.listener
    val back = MenuAction("Back") { model.setStage(MusicWizardStage.Listen) }
    val analysis = listener.listenClipState.now?.analysis ?: run {
        wizardFoot(MenuAction("Listen") { model.setStage(MusicWizardStage.Listen) })
        return
    }
    wizardAsk("Here's what I heard", "Pick another guess where mine is off. Anything can change later in the editor.")
    column(HeardCardStyle.Grid) {
        guessCard("Key", analysis.keyGuesses.take(SHOWN_GUESSES).map { HeardGuess(it.heardText(), it.certainty) }, model.keyPickState, ListenStep.Key)
        val tempos = analysis.tempoGuesses.take(SHOWN_GUESSES).map { HeardGuess(it.heardText(), it.certainty) }
        if (tempos.isNotEmpty()) guessCard("Tempo", tempos, model.tempoPickState, ListenStep.Tempo) {
            clicksCheck(listener, model::clickGrid)
        }
        sectionsCard(listener, model.sectionPickState)
        val expected = listener.listenClipState.now?.expectedTracks ?: ExpectedTracks()
        tracksCard(analysis, listOfNotNull(
            TrackAdd(ListenStep.Chords, model.isAddChordsState).takeIf { expected.chords },
            TrackAdd(ListenStep.Melody, model.isAddMelodyState).takeIf { expected.melody },
            TrackAdd(ListenStep.Bass, model.isAddBassState).takeIf { expected.bass },
            TrackAdd(ListenStep.Drums, model.isAddDrumsState).takeIf { expected.drums },
        ))
    }
    wizardFoot(MenuAction("Build the song") {
        contentScope.launch { model.build()?.let { portal.go(MusicEditorRoute(it)) } }
    }, back)
}

/** What the listen stage shows of its take. */
private enum class TakePhase { Idle, Blocked, Recording, Captured, Hearing, Heard }

/**
 * The [TakePhase] of a listener in [phase], with a take when [hasTake], the mic's [micProblem] when it would not start,
 * and heard for the tracks expected now when [isHeard].
 */
private fun takePhaseOf(phase: ListenPhase, hasTake: Boolean, micProblem: String?, isHeard: Boolean) = when (phase) {
    ListenPhase.Recording, ListenPhase.Saving -> TakePhase.Recording
    ListenPhase.Analyzing -> TakePhase.Hearing
    ListenPhase.Idle -> when {
        !hasTake -> if (micProblem != null) TakePhase.Blocked else TakePhase.Idle
        isHeard -> TakePhase.Heard
        else -> TakePhase.Captured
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

/** The key of the wizard's card, which opens out of the button that launches it. */
internal const val WIZARD_KEY = "music-wizard"

/** The key that carries the section at [index] of a heard take into its place in the music's overview. */
internal fun sectionTravelKey(index: Int) = "heard-section-$index"

private const val SHOWN_GUESSES = 4
private const val ORB_KEY = "listen-orb"
private const val WAVE_KEY = "take-wave"
private const val TIME_KEY = "listen-time"
