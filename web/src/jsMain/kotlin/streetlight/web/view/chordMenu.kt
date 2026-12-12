package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.storeOf
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import streetlight.model.music.Chord
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.text.ChordParser
import streetlight.model.music.text.isInScale
import streetlight.web.model.MusicConfig
import streetlight.web.model.menuChordsOf

/**
 * Renders a switch that keeps only the roots of the scale of [key], over a grid with a row of chords on each root, each
 * square labeled in the notation style of [config] and pressed while [onState] holds its chord. A press hands its chord
 * to [toggle].
 */
context(config: MusicConfig)
fun ViewScope.chordMenu(key: Key, onState: Tap<Set<Chord>>, toggle: (Chord) -> Unit) = column {
    val isScaleFilter = storeOf(true)
    switch("scale filter", isScaleFilter)
    flowBlock(config.notationStyleState) { style ->
        val parser = ChordParser(key)
        flowBlock(isScaleFilter, modify(StudioStyle.ChordGrid, TextSmall)) { isFiltered ->
            val roots = (0 until OCTAVE_SEMITONES).filter { !isFiltered || key.isInScale(key.tonic.value + it) }
            val squares = roots.flatMap { menuChordsOf(Chroma.of(it)) }.associateWith { chord ->
                button({ toggle(chord) }, StudioStyle.ChordSquare) { +parser.writeChord(chord, style) }
            }
            fun display(chords: Set<Chord>) = squares.forEach { (chord, element) ->
                element.setAttribute("aria-pressed", (chord in chords).toString())
            }
            display(onState.now)
            launchEffect("chordMenu") { onState.flow.collect { display(it) } }
        }
    }
}

private const val OCTAVE_SEMITONES = 12
