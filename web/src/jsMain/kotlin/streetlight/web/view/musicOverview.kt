package streetlight.web.view

import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.modifier.*
import kotlinx.css.Color
import kotlinx.css.Flex
import web.html.HTMLElement
import streetlight.model.music.Track
import streetlight.model.music.TrackType
import streetlight.model.music.ui.NotationCell
import streetlight.model.music.ui.SectionCell
import streetlight.web.dom.layout.actionSection
import streetlight.web.model.MusicEditor
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.NotationFocus

/**
 * Renders the overview of the song under its heading: a row of the sections it plays, then a row for each track,
 * where a pass hands [setFocus] the notation it plays.
 */
context(model: MusicEditor)
fun ViewScope.musicTable(setFocus: (MusicEditorFocus?) -> Unit) {
    actionSection("Overview", level = HeadingLevel.H4) {
        flowBlock(model.tableState, OverviewStyle.Grid) { overview ->
            // the grid's rows are its children, so the block that rebuilds them holds the grid
            sectionRow(overview.sectionCells, null) { }
            overview.trackCells.forEach { (track, cells) ->
                sectionRow(cells, track.trackType, { pass -> setFocus(NotationFocus(track.trackId, pass.notationId)) }) { trackLabel(track) }
            }
        }
    }
}

/**
 * Renders a row of an overview grid: [label] in the grid's first column, then a group for each of [cells] across the
 * second, as wide as its share of the song's measures, holding a line for each level of what the track plays there,
 * drawn in the color of [trackType]. A pass's cell hands it to [onPass] when clicked.
 */
fun ViewScope.sectionRow(
    cells: List<SectionCell>,
    trackType: TrackType?,
    onPass: ((NotationCell) -> Unit)? = null,
    label: ViewScope.() -> Unit,
) {
    div(null) { label() }
    div(OverviewStyle.Cells) {
        cells.forEach { cell ->
            div(modify(OverviewStyle.Section, Css.Flex.of(Flex(cell.measures)))) { sectionCells(cell, trackType, onPass) }
        }
    }
}

/** Renders the label of [track] in an overview: its icon and name. */
fun ViewScope.trackLabel(track: Track) = row(AlignItemsCenter) {
    icon(track.trackType.svg.small, Height(3))
    textBlock(track.name, modify(TextSmall, SingleLine))
}

/**
 * Renders the lines of [cell]: the section whole in the song's own row, or a line for each level a track plays there,
 * the notations first, resting where none plays, and each level of arrangement below, blank around its passes.
 */
private fun ViewScope.sectionCells(cell: SectionCell, trackType: TrackType?, onPass: ((NotationCell) -> Unit)?) {
    if (trackType == null) {
        div(OverviewStyle.Line) { overviewCell(cell.name, cell.measures.toDouble(), ZenBg) }
        return
    }
    cell.lines.ifEmpty { listOf(emptyList()) }.forEachIndexed { level, passes ->
        val spaceMod = OverviewStyle.Rest.takeIf { level == 0 }
        div(OverviewStyle.Line) { lineCells(cell.measures, passes, trackType, spaceMod, onPass) }
    }
}

/**
 * Renders a line of [passes] across a section [measures] long, each in the color of [trackType] and handed to
 * [onPass] when clicked, with a cell drawn with [spaceMod] wherever none plays.
 */
private fun ViewScope.lineCells(
    measures: Int,
    passes: List<NotationCell>,
    trackType: TrackType,
    spaceMod: Modifier?,
    onPass: ((NotationCell) -> Unit)?,
) {
    // a pass that runs past its section is drawn to the section's end
    var drawn = 0.0
    passes.forEach { pass ->
        val gap = minOf(pass.start, measures.toDouble()) - drawn
        if (gap > 0) {
            overviewCell(NO_BREAK_SPACE, gap, spaceMod)
            drawn += gap
        }
        val passMeasures = minOf(pass.measures, measures - drawn).takeIf { it > 0 } ?: return@forEach
        drawn += passMeasures
        val onClick = onPass?.let { { it(pass) } }
        overviewCell(pass.name, passMeasures, surfaceOf(trackType.pigment), onClick, transition("card-${pass.notationId}"))
    }
    val space = measures - drawn
    if (space > 0) overviewCell(NO_BREAK_SPACE, space, spaceMod)
}

/**
 * Renders a cell [measures] long, showing its [name] on a ground drawn with [groundMod], which runs [onClick] when
 * clicked. A clicked cell takes [transitionMod] as it runs it, so the card it opens grows out of it alone, however
 * many cells play the same notation.
 */
private fun ViewScope.overviewCell(
    name: String,
    measures: Double,
    groundMod: Modifier?,
    onClick: (() -> Unit)? = null,
    transitionMod: Modifier? = null,
) {
    val cellMod = modify(OverviewStyle.Cell, groundMod, Css.Flex.of(Flex(measures)))
    if (onClick == null) {
        div(cellMod) { textBlock(name, modify(TextSmall, SingleLine)) }
        return
    }
    lateinit var element: HTMLElement
    element = button({
        transitionMod?.let { element.modify(it) }
        onClick()
    }, cellMod) {
        textBlock(name, modify(TextSmall, SingleLine))
    }
}

/** A label that keeps the line of a cell's name where a space has none. */
private const val NO_BREAK_SPACE = " "

// td: prototype of a paint, raised into koala once proven
/**
 * A fill of [pigment] as paint at [share] percent opacity, so each paint reads alike in brightness, with the ink for
 * the text and all that draws from the ink held in the theme's paint ink.
 */
fun surfaceOf(pigment: Pigment, share: Int = 100) = modify(
    Css.BackgroundColorProto.of(ColorMix(pigment.paint, share, Color.transparent)),
    SurfaceInk.of("var(--paint-ink)"),
    SurfaceInkFg.of("rgb(var(--ink))"),
    SurfaceColor.of("rgb(var(--ink))"),
)

private val SurfaceInk = Property<String>("ink", true)
// redeclared, as the root's --ink-fg holds the root's --ink
private val SurfaceInkFg = Property<String>("ink-fg", true)
private val SurfaceColor = Property<String>("color")
