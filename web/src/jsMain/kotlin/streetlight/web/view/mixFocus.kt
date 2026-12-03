package streetlight.web.view

import koala.component.heading6
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.layout.lazyTransTabs
import koala.model.HeadingLevel
import koala.model.MenuAction
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.Mix
import streetlight.model.music.MusicSheet
import streetlight.model.music.nameOf
import streetlight.model.ui.MixTab
import streetlight.model.ui.MusicMixRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.web.dom.layout.actionMenu
import streetlight.web.dom.layout.actionRow
import streetlight.web.dom.layout.actionSection
import streetlight.web.dom.layout.topSection
import streetlight.web.model.MixEditor
import streetlight.web.model.getMixEditor
import streetlight.web.model.portal
import kotlin.uuid.Uuid

/** Renders the mix [initialMix] of [sheet] under its name, with a tab to compose it and one to play it. */
fun ViewScope.mixFocus(initialMix: Mix, sheet: MusicSheet) {
    val editor = app.getMixEditor(contentScope, initialMix, sheet)
    context(editor) {
        topSection(
            label = initialMix.name,
            onBack = { portal.go(MusicStudioIndexRoute) },
        ) {
            lazyTransTabs(paramKey = MusicMixRoute.tabParam.key) {
                MixTab.entries.forEach { mixTab ->
                    tab(mixTab.label, mixTab.svg) {
                        when (mixTab) {
                            MixTab.Compose -> mixComposer()
                            MixTab.Play -> mixPlayer()
                        }
                    }
                }
            }
        }
    }
}

/** Renders the mix's items in the order they are captured, each with its controls, above the overview of its session. */
context(editor: MixEditor)
fun ViewScope.mixComposer() {
    val addId = Id(Uuid.random().toString())
    addNotationPopover(addId)
    actionSection(
        label = "Captures",
        level = HeadingLevel.H4,
        actions = listOf(MenuAction("Add", config = { setPopoverTarget(addId, true) }) { }),
    ) {
        flowBlock(editor.itemsState) { items ->
            items.forEachIndexed { index, item ->
                val track = editor.sheet.tracks.firstOrNull { track -> track.notations.any { it.notationId == item.notationId } }
                    ?: return@forEachIndexed
                actionRow(
                    label = track.nameOf(item.notationId),
                    subtitle = if (item.isGuided) "guided" else null,
                    actions = listOf(
                        MenuAction("Up") { editor.moveItem(index, -1) },
                        MenuAction("Down") { editor.moveItem(index, 1) },
                        MenuAction(if (item.isGuided) "Unguide" else "Guide") { editor.setGuided(index, !item.isGuided) },
                        MenuAction("Remove") { editor.removeItem(index) },
                    ),
                )
            }
            if (items.isEmpty()) textBlock("No captures yet.", modify(TextAlignCenter, Italic, TextSmall, OpacityHigh))
        }
    }
    mixOverview()
}

/** Renders the overview of the mix's session: a row of its captures and the song's sections, then a row for each track. */
context(editor: MixEditor)
fun ViewScope.mixOverview() {
    actionSection("Overview", level = HeadingLevel.H4) {
        flowBlock(editor.tableState, OverviewStyle.Grid) { overview ->
            // the grid's rows are its children, so the block that rebuilds them holds the grid
            sectionRow(overview.sectionCells, null) { }
            overview.trackCells.forEach { (track, cells) ->
                sectionRow(cells, track.trackType) { trackLabel(track) }
            }
        }
    }
}

/** A popover with [id] listing each track's notations and arrangements, each added to the mix when picked. */
context(editor: MixEditor)
private fun ViewScope.addNotationPopover(id: Id) {
    popover(id) { popover ->
        column(Padding(2)) {
            editor.sheet.tracks.forEach { track ->
                val notationIds = track.notations.map { it.notationId } + track.arrangements.map { it.notationId }
                if (notationIds.isEmpty()) return@forEach
                filigree { heading6(track.name) }
                actionMenu(notationIds.map { notationId ->
                    MenuAction(track.nameOf(notationId)) {
                        popover.close()
                        editor.addNotation(notationId)
                    }
                })
            }
        }
    }
}
