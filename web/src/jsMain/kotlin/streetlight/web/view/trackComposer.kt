package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.modifier.*
import kotlinx.css.Flex
import kotlinx.css.LinearDimension
import streetlight.model.music.TrackType
import streetlight.model.music.nameOf
import streetlight.model.music.ui.Motif
import streetlight.web.model.TrackEditor

/** Renders the composer of the track of [model]: the grid of the sections it plays, above the shelf of its motifs. */
context(model: TrackEditor)
fun ViewScope.trackComposer() {
    column {
        trackGrid()
        motifShelf()
    }
}

/** Renders a cell for each section of the song under its name, holding the name of what the track plays there. */
context(model: TrackEditor)
private fun ViewScope.trackGrid() {
    flowBlock(model.cellsState, OverviewStyle.Cells) { cells ->
        val track = model.trackState.now
        cells.forEach { cell ->
            div(modify(OverviewStyle.Section, Css.Flex.of(Flex(cell.measures)))) {
                textBlock(cell.name, modify(TextSmall, InkDimFg, SingleLine))
                val notationId = cell.notationId
                if (notationId == null) {
                    div(modify(OverviewStyle.Cell, OverviewStyle.Rest)) { textBlock(NO_BREAK_SPACE, TextSmall) }
                } else {
                    div(modify(OverviewStyle.Cell, ColorBg(track.trackType.pigment))) {
                        textBlock(track.nameOf(notationId), modify(TextSmall, SingleLine))
                    }
                }
            }
        }
    }
}

/** Renders the motifs of the track of [model], each as wide as it would be in the grid. */
context(model: TrackEditor)
private fun ViewScope.motifShelf() {
    flowBlock(model.cellsState) { cells ->
        val total = cells.sumOf { it.measures }
        val gaps = (cells.size - 1).coerceAtLeast(0) * OverviewStyle.SECTION_GAP_PX
        flowBlock(model.motifsState, ComposerStyle.Shelf) { motifs ->
            val trackType = model.trackState.now.trackType
            motifs.forEach { motif(it, trackType, total, gaps) }
        }
    }
}

/**
 * Renders [motif] in the color of [trackType], as wide as its share of [total] measures across the width left by
 * [gaps] pixels of gaps between sections.
 */
private fun ViewScope.motif(motif: Motif, trackType: TrackType, total: Int, gaps: Int) {
    val width = Width.of(LinearDimension("calc((100% - ${gaps}px) * ${motif.measures} / ${total.coerceAtLeast(1)})"))
    div(modify(OverviewStyle.Cell, ColorBg(trackType.pigment), width)) {
        textBlock(motif.name, modify(TextSmall, SingleLine))
    }
}

/** A label that keeps the line of an empty cell. */
private const val NO_BREAK_SPACE = " "
