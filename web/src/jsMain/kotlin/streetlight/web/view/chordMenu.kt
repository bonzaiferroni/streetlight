package streetlight.web.view

import kampfire.model.storeOf
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.modifier.*
import kotlinx.coroutines.flow.merge
import streetlight.model.music.Chord
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.toMidi
import streetlight.model.music.text.ChordParser
import streetlight.model.music.text.isInScale
import streetlight.web.model.ChordEditor
import streetlight.web.model.MusicConfig
import streetlight.web.model.menuChordsOf
import web.html.HTMLButtonElement

/**
 * Renders a switch that keeps only the chords whose tones all fall in the scale of [key], over a grid with a row of
 * chords on each root, each in the column of its quality, each square labeled in the notation style of [config], pressed
 * while [model] has its lane and disabled while its notes hold it. A press toggles its lane. A root with no chord kept
 * has no row.
 */
context(config: MusicConfig, model: ChordEditor)
fun ViewScope.chordMenu(key: Key) = column(Gap0) {
    val isScaleFilter = storeOf(true)
    row(modify(AlignItemsCenter, Padding(1), ZenBg)) {
        heading(HeadingLevel.H4, "Chord Lanes", Flex1)
        switch("scale filter", isScaleFilter)
    }
    flowBlock(config.notationStyleState) { style ->
        val parser = ChordParser(key)
        flowBlock(isScaleFilter, modify(StudioStyle.ChordGrid, TextSmall)) { isFiltered ->
            // a chord the filter hides leaves its cell empty, so the others keep their quality's column
            val rows = (0 until OCTAVE_SEMITONES)
                .map { root ->
                    menuChordsOf(Chroma.of(root)).map { chord -> chord.takeIf { !isFiltered || it.isInScaleOf(key) } }
                }
                .filter { row -> row.any { it != null } }
            val squares = mutableMapOf<Chord, HTMLButtonElement>()
            rows.flatten().forEach { chord ->
                if (chord == null) div(null)
                else squares[chord] = button({ model.toggleLane(chord) }, StudioStyle.ChordSquare) {
                    +parser.writeChord(chord, style)
                }
            }
            fun display() = squares.forEach { (chord, element) ->
                element.setAttribute("aria-pressed", (chord in model.lanesState.now).toString())
                element.setAttribute("aria-disabled", (chord in model.usedChordsState.now).toString())
            }
            display()
            launchEffect("chordMenu") { merge(model.lanesState.flow, model.usedChordsState.flow).collect { display() } }
        }
    }
}

/** Whether every tone of this chord falls in the scale of [key]. */
private fun Chord.isInScaleOf(key: Key) = toMidi(key).all { key.isInScale(it) }

private const val OCTAVE_SEMITONES = 12
