package streetlight.web.view

import koala.SvgFile
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.model.HeadingLevel
import koala.model.IconAction
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.MelodyTrack
import streetlight.model.music.PolyTrack
import streetlight.model.music.nameOf
import streetlight.model.music.trackOrNullOf
import streetlight.model.music.ui.lyricsOf
import streetlight.model.studio.StudioDb
import streetlight.web.dom.component.confirmPopover
import streetlight.web.dom.layout.actionCard
import streetlight.web.dom.layout.cardExpandKey
import streetlight.web.dom.layout.actionRow
import streetlight.web.dom.layout.actionSection
import streetlight.web.layout.cell
import streetlight.web.layout.columnRow
import streetlight.web.layout.fitCellGrid
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicEditorFocus
import streetlight.web.model.MusicHost
import streetlight.web.model.NotationFocus
import streetlight.web.model.TrackEditor
import streetlight.web.model.TrackFocus
import kotlin.uuid.Uuid

context(config: MusicConfig, host: MusicHost, db: StudioDb)
fun ViewScope.trackEditor(focus: TrackFocus, setFocus: (MusicEditorFocus?) -> Unit) {
    val model = TrackEditor(contentScope, focus.trackId, host)
    val track = host.readTrack(focus.trackId)
    val cardMod = modify(Outline, BorderRadius1)

    context(model) {
        actionCard(
            label = track.name,
            level = HeadingLevel.H3,
            actions = clipActions(focus.trackId, null),
            mod = modify(ColorBg(track.trackType.pigment, 50), OutlineLow, expand(cardExpandKey(focus.trackId.toString()))),
            svg = track.trackType.svg.large,
            onBack = { setFocus(null) },
        ) {
            card(modify(PaperBg, cardMod)) {
                trackDetails()
                trackComposer()
                flowBlock(model.warningsState) { warnings ->
                    warnings.forEach { textBlock("Warning: $it", modify(TextSmall, InkDimFg)) }
                }
            }
            columnRow(Gap(1)) {
                card(cardMod) {
                    notationsSection(setFocus)
                }
                card(cardMod) {
                    arrangementsSection()
                }
            }
        }
    }
}

/**
 * Renders the properties of the track of [model] as cells: its capo, the capo it sounds at when the music has one, the
 * sections it plays, the instrument of a melody or poly track, and the lyrics sung with a melody.
 */
context(model: TrackEditor, host: MusicHost)
private fun ViewScope.trackDetails() {
    flowBlock(model.sheetState) { sheet ->
        val track = sheet.trackOrNullOf(model.trackState.now.trackId) ?: return@flowBlock
        val music = sheet.music
        fitCellGrid(modify(BorderRadius1, OverflowClip, Outline, WidthFitContent, AlignSelfEnd)) {
            cell("Capo", track.capo?.toString() ?: "none")
            music.capo?.let { cell("Sounds", "capo ${it + (track.capo ?: 0)}") }
            val played = music.sections.count { it.sectionId in track.sections }
            cell("Sections", "$played of ${music.sections.size}")
            if (track is PolyTrack) cell("Instrument", track.instrument.label)
            if (track is MelodyTrack) {
                cell("Instrument", track.instrument.label)
                cell("Lyrics", sheet.tracks.lyricsOf(track)?.name ?: "none")
            }
        }
    }
}

/**
 * Renders the notations of the track of [model] under a heading whose plus adds one, each a row whose label hands it to
 * [setFocus] to edit its notes, with an icon that removes it once confirmed.
 */
context(model: TrackEditor)
private fun ViewScope.notationsSection(setFocus: (MusicEditorFocus?) -> Unit) {
    val trackId = model.trackState.now.trackId
    actionSection(
        label = "Notations",
        level = HeadingLevel.H4,
        icons = listOf(IconAction(SvgFile.Plus.small, "New") { setFocus(NotationFocus(trackId, model.addNotation())) }),
    ) {
        flowBlock(model.notationsState, modify(FlexColumn, Gap(1))) { notations ->
            val track = model.trackState.now
            notations.forEach { notation ->
                val notationId = notation.notationId
                val name = track.nameOf(notationId)
                val removeId = Id(Uuid.random().toString())
                confirmPopover(removeId, "Remove $name?", "Remove") { model.removeNotation(notationId) }
                actionRow(
                    label = name,
                    onClick = { setFocus(NotationFocus(trackId, notationId)) },
                    icons = listOf(IconAction(SvgFile.Trash.small, "Remove", config = { setPopoverTarget(removeId, true) }) { }),
                )
            }
            if (notations.isEmpty()) textBlock("No notations yet.", modify(TextSmall, InkDimFg))
        }
    }
}

/**
 * Renders the arrangements of the track of [model] that belong to no section under a heading, each a row with an icon
 * that removes it once confirmed.
 */
context(model: TrackEditor)
private fun ViewScope.arrangementsSection() {
    actionSection(label = "Arrangements", level = HeadingLevel.H4) {
        flowBlock(model.arrangementsState, modify(FlexColumn, Gap(1))) { arrangements ->
            arrangements.forEach { arrangement ->
                val removeId = Id(Uuid.random().toString())
                confirmPopover(removeId, "Remove ${arrangement.name}?", "Remove") { model.removeNotation(arrangement.notationId) }
                actionRow(
                    label = arrangement.name,
                    icons = listOf(IconAction(SvgFile.Trash.small, "Remove", config = { setPopoverTarget(removeId, true) }) { }),
                )
            }
            if (arrangements.isEmpty()) textBlock("No arrangements yet.", modify(TextSmall, InkDimFg))
        }
    }
}
