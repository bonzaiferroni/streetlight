package streetlight.web.view

import kampfire.model.MutableTap
import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.OrbSize
import koala.dom.component.button
import koala.dom.component.checkChip
import koala.dom.component.column
import koala.dom.component.orbButton
import koala.dom.component.row
import koala.dom.component.textBlock
import koala.dom.launchEffect
import koala.dom.layout.flowBlock
import koala.modifier.*
import streetlight.model.music.ChordQuality
import streetlight.model.music.analysis.BeatGrid
import streetlight.model.music.analysis.ClipSection
import streetlight.model.music.analysis.HeardChord
import streetlight.model.music.analysis.ListenStep
import streetlight.web.model.Listener
import streetlight.web.model.TONIC_NAMES
import streetlight.web.utility.toDurationText
import web.animations.awaitAnimationFrame

/** A guess shown as [text], made with [certainty] from 0 to 1. */
data class HeardGuess(val text: String, val certainty: Double)

/** A track heard at [step], added to the music while [isAdded] holds. */
private class TrackAdd(val step: ListenStep, val isAdded: MutableTap<Boolean>)

/**
 * Renders a card of the [guesses] heard at [step] under [label]: the one [pick] holds, large, with how sure it is, and
 * the others to pick instead, or the likeliest alone without [pick]. [check] adds a way to check it by ear.
 */
fun ViewScope.guessCard(
    label: String,
    guesses: List<HeardGuess>,
    pick: MutableTap<Int>?,
    step: ListenStep,
    check: (ViewScope.() -> Unit)? = null,
) = column(modify(HeardCardStyle.Card, unfold(heardKey(step)))) {
    row(HeardCardStyle.Head) {
        textBlock(label, HeardCardStyle.Label)
        check?.invoke(this@guessCard)
    }
    fun ViewScope.guess(index: Int) {
        val guess = guesses.getOrNull(index) ?: return
        textBlock(guess.text, HeardCardStyle.Value)
        textBlock(certaintyText(guess.certainty), HeardCardStyle.Certainty)
            .style.setProperty(HeardCardStyle.CertaintyVar, guess.certainty.toString())
        if (pick == null) return
        row(HeardCardStyle.Others) {
            guesses.forEachIndexed { other, otherGuess ->
                if (other != index) button(otherGuess.text, { pick.set(other) }, Secondary)
            }
        }
    }
    if (pick == null) guess(0) else flowBlock(pick) { index -> column(Gap(1)) { guess(index) } }
}

/**
 * Renders the cards of the key and the tempo the [listener]'s recording was heard in, each with the other guesses to
 * pick instead, the tempo with a way to check it by ear.
 */
fun ViewScope.guessCards(listener: Listener) {
    val analysis = listener.analysisState.now ?: return
    val keys = analysis.keyGuesses.take(SHOWN_GUESSES).map { HeardGuess(it.heardText(), it.certainty) }
    if (keys.isNotEmpty()) guessCard("Key", keys, listener.keyPickState, ListenStep.Key)
    val tempos = analysis.tempoGuesses.take(SHOWN_GUESSES).map { HeardGuess(it.heardText(), it.certainty) }
    if (tempos.isNotEmpty()) guessCard("Tempo", tempos, listener.tempoPickState, ListenStep.Tempo) {
        clicksCheck(listener) { listener.clickGridOf(listener.tempoPickState.now) }
    }
}

/**
 * Renders a card of the sections the [listener]'s recording was heard to hold: its wave in their colors, a block for
 * each, as wide as it is long, that the listener's section pick selects and plays, and the start, bars and chords of
 * the one picked.
 */
fun ViewScope.sectionsCard(listener: Listener) {
    val pick = listener.sectionPickState
    val analysis = listener.analysisState.now ?: return
    val grid = analysis.beatGrid ?: return
    val wave = listener.waveState.now ?: return
    val sections = analysis.sections
    column(modify(HeardCardStyle.Card, HeardCardStyle.Wide, unfold(heardKey(ListenStep.Sections)))) {
        row(HeardCardStyle.Head) {
            textBlock("Sections", HeardCardStyle.Label)
            textBlock("${sections.size} in ${wave.durationSeconds.toDurationText()}", HeardCardStyle.Note)
        }
        recordedWave(wave, listener::playheadSeconds, { listener.play(it) }, sections, grid)
        flowBlock(pick) { index ->
            val picked = sections.getOrNull(index) ?: return@flowBlock
            column(Gap(1.5)) {
                row(HeardCardStyle.Strip) {
                    sections.forEachIndexed { at, section ->
                        button(section.name, {
                            pick.set(at)
                            listener.play(section)
                        }, modify(HeardCardStyle.Block, HeardCardStyle.Picked.takeIf { at == index }, travel(sectionTravelKey(at)))).apply {
                            style.setProperty(HeardCardStyle.HueVar, "var(--${sectionHueOf(section.group)})")
                            style.setProperty("flex-grow", "${section.endBeat - section.startBeat}")
                        }
                    }
                }
                sectionDetail(listener, picked, grid, analysis.chords)
            }
        }
    }
}

/** The start, bars and chords of [section] on [grid], with a button that plays it, or stops whatever plays. */
private fun ViewScope.sectionDetail(listener: Listener, section: ClipSection, grid: BeatGrid, chords: List<HeardChord>) =
    column(HeardCardStyle.Detail) {
        row(modify(AlignItemsCenter, Gap(1.25))) {
            flowBlock(listener.isPlayingState) { isPlaying ->
                if (isPlaying) orbButton(SvgFile.PlayerStop.large, "Stop", listener::stopPlayback, OrbSize.Tiny)
                else orbButton(SvgFile.PlayerPlay.large, "Play", { listener.play(section) }, OrbSize.Tiny)
            }
            textBlock(section.name)
            textBlock(
                "${grid.beatSeconds[section.startBeat].toDurationText()} · ${section.barsOn(grid)} bars",
                HeardCardStyle.Note,
            )
        }
        if (chords.size >= section.endBeat) row(HeardCardStyle.Chart) {
            section.chartOf(chords, grid).forEach { bar -> textBlock(bar, HeardCardStyle.Bar) }
        }
    }.apply { style.setProperty(HeardCardStyle.HueVar, "var(--${sectionHueOf(section.group)})") }

/**
 * Renders a card of the tracks the [listener]'s recording was heard to hold, of those it listened for, each with what
 * was heard of it and a chip that keeps it expected, so it is added.
 */
fun ViewScope.tracksCard(listener: Listener) {
    val analysis = listener.analysisState.now ?: return
    val heardFor = analysis.heardFor
    val adds = listOfNotNull(
        TrackAdd(ListenStep.Chords, listener.isChordsState).takeIf { heardFor.chords },
        TrackAdd(ListenStep.Melody, listener.isMelodyState).takeIf { heardFor.melody },
        TrackAdd(ListenStep.Bass, listener.isBassState).takeIf { heardFor.bass },
        TrackAdd(ListenStep.Drums, listener.isDrumsState).takeIf { heardFor.drums },
    )
    val heard = adds.mapNotNull { add -> analysis.heardText(add.step)?.let { add to it } }
    if (heard.isEmpty()) return
    column(modify(HeardCardStyle.Card, HeardCardStyle.Wide)) {
        textBlock("Tracks", HeardCardStyle.Label)
        heard.forEach { (add, text) ->
            row(modify(HeardCardStyle.Track, unfold(heardKey(add.step)))) {
                textBlock(add.step.name)
                textBlock(text, InkDimFg)
                checkChip(add.isAdded, "Add")
            }
        }
    }
}

/**
 * A button that plays the [listener]'s recording with a click on each beat of the grid [grid] gives when pressed, and a
 * dot that flashes with each beat, gold on the first of a bar.
 */
fun ViewScope.clicksCheck(listener: Listener, grid: () -> BeatGrid?) = row(modify(AlignItemsCenter, Gap(1))) {
    val dot = row(HeardCardStyle.BeatDot) { }
    var clicked: BeatGrid? = null
    button("Play with clicks", {
        clicked = grid()
        listener.togglePlayback(withClicks = true, clicked)
    }, Secondary)
    launchEffect("clicksCheck") {
        var shown = -1
        while (true) {
            awaitAnimationFrame()
            val seconds = listener.playheadSeconds() ?: continue
            val grid = clicked ?: continue
            val beat = grid.beatSeconds.indexOfLast { it <= seconds }
            if (beat == shown || beat < 0) continue
            shown = beat
            if (grid.isDownbeat(beat)) dot.modify(HeardCardStyle.Downbeat) else dot.unmodify(HeardCardStyle.Downbeat)
            dot.trigger(HeardCardStyle.Beat)
        }
    }
}

/** The name of the theme color of the sections of [group], the colors repeating after six groups. */
fun sectionHueOf(group: Int) = SECTION_HUES[group.mod(SECTION_HUES.size)]

private const val SHOWN_GUESSES = 4

private val SECTION_HUES = listOf("gold", "cyan", "magenta", "sea-green", "purple", "red")

private fun certaintyText(certainty: Double) = when {
    certainty > 0.6 -> "Sure of it"
    certainty > 0.3 -> "Fairly sure"
    else -> "A guess"
}

/** The bars this section lasts on [grid]. */
private fun ClipSection.barsOn(grid: BeatGrid) = (endBeat - startBeat + grid.meter.beats - 1) / grid.meter.beats

/** The bars of the section heard in [chords] on [grid], a bar's chords in order joined by `/`, as `G/Em`. */
private fun ClipSection.chartOf(chords: List<HeardChord>, grid: BeatGrid) =
    (startBeat until endBeat step grid.meter.beats).map { barStart ->
        chords.subList(barStart, minOf(barStart + grid.meter.beats, endBeat)).map { it.chordText }.distinct().joinToString("/")
    }

private val HeardChord.chordText get() = TONIC_NAMES[root.value] + if (quality == ChordQuality.Minor) "m" else ""
