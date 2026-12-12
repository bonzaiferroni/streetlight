package streetlight.web.view

import kampfire.model.Tap
import kampfire.model.storeOf
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import streetlight.model.music.Chord
import streetlight.model.music.ChordQuality
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Seventh
import streetlight.model.music.text.ChordParser
import streetlight.model.music.text.isInScale
import streetlight.web.model.MusicConfig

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

/** The chords the menu offers on [root], the plain chord first. */
private fun menuChordsOf(root: Chroma) = listOf(
    chordOf(root, ChordQuality.Major),
    chordOf(root, ChordQuality.Minor),
    chordOf(root, ChordQuality.Major, Seventh.Minor),
    chordOf(root, ChordQuality.Major, Seventh.Major),
    chordOf(root, ChordQuality.Minor, Seventh.Minor),
    chordOf(root, ChordQuality.Sus4),
    chordOf(root, ChordQuality.Diminished),
)

private fun chordOf(root: Chroma, quality: ChordQuality, seventh: Seventh? = null) =
    Chord(root, quality, seventh, extension = null, alterations = emptySet(), additions = emptySet(), bass = null)

private const val OCTAVE_SEMITONES = 12
