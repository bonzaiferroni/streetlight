package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.button
import koala.dom.component.column
import koala.dom.component.textField
import koala.dom.layout.flowBlock
import koala.dom.layout.wizardAsk
import koala.dom.layout.wizardCard
import koala.dom.layout.wizardFoot
import koala.layout.WizardStyle
import koala.model.MenuAction
import koala.modifier.*
import kotlinx.coroutines.launch
import streetlight.model.ui.MusicEditorRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.web.model.ListenPhase
import streetlight.web.model.Listener
import streetlight.web.model.MusicWizard
import streetlight.web.model.MusicWizardStage
import streetlight.web.model.getMusicWizard
import streetlight.web.model.portal

/** Renders the wizard that makes a music from a recording of it. */
fun ViewScope.musicWizardFocus() {
    val model = app.getMusicWizard(contentScope)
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

/** Renders the stage that asks the music's name, which becomes the wizard's title once given, and its artist, if any. */
context(model: MusicWizard)
private fun ViewScope.nameStage() {
    val submit = { model.submitName(); Unit }
    wizardAsk("What's the song called?", "You can change it later.")
    textField(model.nameState, placeholder = "Song title", textMod = WizardStyle.Answer, onEnterSubmit = submit)
    textField(model.artistState, placeholder = "Artist, if you like", textMod = WizardStyle.Answer, onEnterSubmit = submit)
    wizardFoot(next = MenuAction("Next", onClick = submit))
}

/**
 * Renders the stage that records the song and analyzes it, its question, deck and next step following the
 * [ListenPhase]: the mic, then the recording growing as it records, then the recording to play back, then what each
 * step of its analysis finds.
 */
context(model: MusicWizard)
private fun ViewScope.listenStage() {
    val listener = model.listener
    flowBlock(listener.phaseState) { phase ->
        column(Gap(3)) {
            listenAsk(listener, phase)
            listenFor(listener)
            listenDeck(listener, phase)
            listenFoot(listener, phase)
        }
    }
}

/**
 * The question the listen stage asks in [phase], and its hint, following the analysis of the [listener]'s recording.
 */
private fun ViewScope.listenAsk(listener: Listener, phase: ListenPhase) = when (phase) {
    ListenPhase.Idle -> wizardAsk(
        "Play it for me",
        "Play a recording near your mic, perform it live, or import one. The whole song gives me the most to go on.",
    )
    ListenPhase.Blocked -> wizardAsk("I can't hear you", "Your browser blocked the mic. Allow it for this site, then try again.")
    ListenPhase.Recording -> wizardAsk("Listening", "Stop when the song ends.")
    ListenPhase.Recorded -> flowBlock(listener.isAnalyzingState) { isAnalyzing ->
        if (isAnalyzing) wizardAsk("Analyzing...", "This takes a few seconds.")
        else flowBlock(listener.isAnalyzedState) { isAnalyzed ->
            if (isAnalyzed) wizardAsk("Got it", "Change what I listen for and I'll hear it again.")
            else wizardAsk("Got it", "Play it back to check it, or record it again.")
        }
    }
}

/**
 * The way on from the listen stage in [phase], following the analysis of the [listener]'s recording: the next step it
 * names, and back to the name while nothing runs.
 */
context(model: MusicWizard)
private fun ViewScope.listenFoot(listener: Listener, phase: ListenPhase) {
    val back = MenuAction("Back") { model.setStage(MusicWizardStage.Name) }
    when (phase) {
        ListenPhase.Idle, ListenPhase.Blocked -> wizardFoot(MenuAction("Start listening") { listener.toggleRecording() }, back)
        ListenPhase.Recording -> wizardFoot(MenuAction("Stop") { listener.toggleRecording() })
        ListenPhase.Recorded -> flowBlock(listener.isAnalyzingState) { isAnalyzing ->
            if (isAnalyzing) wizardFoot(MenuAction("Analyzing") { }, isBusy = true)
            else flowBlock(listener.isAnalyzedState) { isAnalyzed ->
                if (isAnalyzed) wizardFoot(MenuAction("Review") { model.setStage(MusicWizardStage.Review) }, back)
                else {
                    val label = if (listener.analysisState.now == null) "Analyze" else "Analyze again"
                    wizardFoot(MenuAction(label) { model.analyze() }, back)
                }
            }
        }
    }
}

/**
 * Renders the stage that reviews what the recording was heard to hold: the key, with others to pick, the tempo, to
 * check by ear, the sections, to play one by one, and the tracks, to add or leave out, then builds the music from them.
 */
context(model: MusicWizard)
private fun ViewScope.reviewStage() {
    val listener = model.listener
    val back = MenuAction("Back") { model.setStage(MusicWizardStage.Listen) }
    if (listener.analysisState.now == null) {
        wizardFoot(MenuAction("Listen") { model.setStage(MusicWizardStage.Listen) })
        return
    }
    wizardAsk("Here's what I heard", "Pick another guess where mine is off. Anything can change later in the editor.")
    column(HeardCardStyle.Grid) {
        guessCards(listener)
        sectionsCard(listener)
        tracksCard(listener)
    }
    wizardFoot(MenuAction("Build the song") {
        contentScope.launch { model.build()?.let { portal.go(MusicEditorRoute(it)) } }
    }, back)
}

/** The key of the wizard's card, which opens out of the button that launches it. */
internal const val WIZARD_KEY = "music-wizard"

/** The key that carries the section at [index] of a heard recording into its place in the music's overview. */
internal fun sectionTravelKey(index: Int) = "heard-section-$index"

