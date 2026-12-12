package streetlight.web.view

import kampfire.model.storeOf
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import kotlinx.coroutines.flow.merge
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.text.ChordParser
import streetlight.model.music.text.isInScale
import streetlight.web.model.ChordEditor
import streetlight.web.model.MusicConfig
import streetlight.web.model.menuChordsOf

/**
 * Renders a switch that keeps only the roots of the scale of [key], over a grid with a row of chords on each root, each
 * square labeled in the notation style of [config], pressed while [model] has its lane and disabled while its notes
 * hold it. A press toggles its lane.
 */
context(config: MusicConfig, model: ChordEditor)
fun ViewScope.chordMenu(key: Key) = column {
    val isScaleFilter = storeOf(true)
    switch("scale filter", isScaleFilter)
    flowBlock(config.notationStyleState) { style ->
        val parser = ChordParser(key)
        flowBlock(isScaleFilter, modify(StudioStyle.ChordGrid, TextSmall)) { isFiltered ->
            val roots = (0 until OCTAVE_SEMITONES).filter { !isFiltered || key.isInScale(key.tonic.value + it) }
            val squares = roots.flatMap { menuChordsOf(Chroma.of(it)) }.associateWith { chord ->
                button({ model.toggleLane(chord) }, StudioStyle.ChordSquare) { +parser.writeChord(chord, style) }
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

private const val OCTAVE_SEMITONES = 12
