package streetlight.web.view

import koala.component.heading6
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.layout.itemsBlock
import koala.dom.layout.lazyTransTabs
import koala.model.HeadingLevel
import koala.model.IconAction
import koala.model.MenuAction
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.Clip
import streetlight.model.music.Mix
import streetlight.model.music.MixNotation
import streetlight.model.music.trackOrNullOf
import koala.dom.layout.OrderHandle
import koala.dom.layout.orderColumn
import koala.dom.flowModifier
import kampfire.model.tapOf
import streetlight.model.music.MusicSheet
import streetlight.model.music.labelText
import streetlight.model.music.nameOf
import streetlight.model.ui.MixTab
import streetlight.model.ui.MusicMixRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.web.dom.component.confirmPopover
import streetlight.web.dom.layout.actionMenu
import streetlight.web.dom.layout.actionRow
import streetlight.web.dom.layout.actionSection
import streetlight.web.dom.layout.topSection
import kotlinx.css.Flex
import kotlinx.css.px
import koala.component.IconStyle
import koala.SvgFile
import streetlight.web.model.MixEditor
import streetlight.web.model.MixSession
import streetlight.web.model.MixStage
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicPlayer
import streetlight.web.model.TONIC_NAMES
import streetlight.web.model.getMixSession
import streetlight.web.model.getMixEditor
import streetlight.web.model.portal
import kotlin.uuid.Uuid

/** Renders the mix [initialMix] of [sheet] under its name, with a tab to compose it and one to play it. */
context(config: MusicConfig, player: MusicPlayer)
fun ViewScope.mixFocus(initialMix: Mix, sheet: MusicSheet) {
    val editor = app.getMixEditor(contentScope, initialMix, sheet)
    // a session left running when the mix closes would keep sounding
    onDispose { player.stop() }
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
        orderColumn(editor.itemsState, { it.notationId }, editor::setItems, modify(Transitioner, FlexColumn, Gap(1))) { item ->
            captureRow(item)
        }
        textBlock("No captures yet.", modify(TextAlignCenter, Italic, TextSmall, OpacityHigh))
            .flowModifier(editor.itemsState.tapOf { it.isNotEmpty() }, DisplayNone, contentScope)
    }
    mixOverview()
}

/** Renders the row of the capture [item], with its grip and its guide, timekeeping and remove actions. */
context(handle: OrderHandle, editor: MixEditor)
private fun ViewScope.captureRow(item: MixNotation) {
    val notationId = item.notationId
    val name = editor.sheet.trackOrNullOf(notationId)?.nameOf(notationId) ?: return
    row(modify(AlignItemsCenter, ZenBg)) {
        handle.grip(icon(SvgFile.GripVertical.small, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Move"))))
        // the item as it stands, as the row outlives an edit to it
        flowBlock(editor.itemsState.tapOf { items -> items.firstOrNull { it.notationId == notationId } }, Flex1) { current ->
            val isGuided = current?.isGuided == true
            val keepsTime = current?.keepsTime == true
            actionRow(
                label = name,
                subtitle = listOfNotNull("guided".takeIf { isGuided }, "keeps time".takeIf { keepsTime })
                    .joinToString(" · ").ifEmpty { null },
                actions = listOf(
                    MenuAction(if (isGuided) "Unguide" else "Guide") { editor.setGuided(notationId, !isGuided) },
                    MenuAction(if (keepsTime) "Free time" else "Keep time") { editor.setKeepsTime(notationId, !keepsTime) },
                    MenuAction("Remove") { editor.removeItem(notationId) },
                ),
                background = null,
            )
        }
    }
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

/**
 * A popover with [id] listing each track's notations and arrangements the mix holds none of, each added to the mix when
 * picked.
 */
context(editor: MixEditor)
private fun ViewScope.addNotationPopover(id: Id) {
    popover(id) { popover ->
        flowBlock(editor.itemsState, Padding(2)) {
            editor.sheet.tracks.forEach { track ->
                val notationIds = (track.notations.map { it.notationId } + track.arrangements.map { it.notationId })
                    .filter { !editor.holdsNotation(it) }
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

/** Renders the controls of a session of the mix as it stands, the stage it is in, and a strip of its stages. */
context(editor: MixEditor, config: MusicConfig)
fun ViewScope.mixPlayer() {
    // a session follows the mix as composed, so its timeline matches what it captures
    flowBlock(editor.mixState) { mix ->
        val session = app.getMixSession(contentScope, mix, editor.sheet, config)
        row(modify(AlignSelfCenter, AlignItemsCenter)) {
            button(SvgFile.PlayerRecord.filled, { session.record() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Record")))
            button(SvgFile.PlayerStop.filled, { session.stop() }, modify(IconStyle.DefaultMod, Attribute.AriaLabel.to("Stop")))
            switch("Click", config.isClickOnState)
            flowBlock(session.isCalibratedState) { isCalibrated ->
                if (!isCalibrated) flowBlock(session.isCalibratingState) { isCalibrating ->
                    button(if (isCalibrating) "Calibrating" else "Calibrate", { session.calibrate() })
                }
            }
        }
        flowBlock(session.clipIdState) { clipId ->
            if (clipId != null) row(modify(AlignSelfCenter, AlignItemsCenter)) {
                button("Play take", { session.playWave() })
                button("Save", { session.saveWave() })
            }
        }
        flowBlock(session.stageState) { stage ->
            textBlock(stageLabelOf(session, stage), modify(TextAlignCenter, TextSmall))
        }
        mixStageStrip(session)
        mixClips(session)
    }
}

/** Renders the clips saved of the mix, newest first. */
private fun ViewScope.mixClips(session: MixSession) {
    actionSection(label = "Clips") {
        itemsBlock(session.clipsState, gapRems = null) { clip -> mixClipRow(session, clip) }
        textBlock("No saved clips yet.", modify(TextAlignCenter, Italic, TextSmall, OpacityHigh))
            .flowModifier(session.clipsState.tapOf { it.isNotEmpty() }, DisplayNone, contentScope)
    }
}

/** Renders [clip] under its label and what it was played at, with its play and remove actions. */
private fun ViewScope.mixClipRow(session: MixSession, clip: Clip) {
    val removeId = Id(Uuid.random().toString())
    confirmPopover(removeId, "Remove ${clip.labelText}?", "Remove") { session.removeClip(clip.clipId) }
    actionRow(
        label = clip.labelText,
        subtitle = "${clip.bpm} bpm · ${clip.meter} · ${TONIC_NAMES[clip.soundingKey.tonic.value]} ${clip.soundingKey.mode.name}",
        icons = listOf(
            IconAction(SvgFile.PlayerPlay.small, "Play") { session.playClip(clip.clipId) },
            IconAction(SvgFile.Trash.small, "Remove", config = { setPopoverTarget(removeId, true) }) { },
        ),
    )
}

/**
 * Renders the session's stages as a strip, each as wide as its share of the session: the lead-in, each capture in the
 * color of its track, then the performance, with a marker at the playhead while it records.
 */
fun ViewScope.mixStageStrip(session: MixSession) {
    val timeline = session.timeline
    val sheet = session.sheet
    lateinit var marker: web.html.HTMLElement
    row(modify(PositionRelative, Height(3), Gap(0), BorderRadius1, OverflowClip)) {
        div(modify(VoidBg, Css.Flex.of(Flex(timeline.captures.firstOrNull()?.windowTick ?: timeline.performanceTick))))
        timeline.captures.forEachIndexed { index, capture ->
            val end = timeline.captures.getOrNull(index + 1)?.windowTick ?: timeline.performanceTick
            val pigment = sheet.tracks.first { it.trackId == capture.trackId }.trackType.pigment
            div(modify(ColorBg(pigment), Css.Flex.of(Flex(end - capture.windowTick))))
        }
        div(modify(ZenBg, Css.Flex.of(Flex(timeline.endTick - timeline.performanceTick))))
        marker = div(modify(PositionAbsolute, PrimaryBg, Height100Pct, Css.Width.of(2.px), Css.Top.of(0.px)))
    }
    launchEffect("mixStageStrip") {
        session.playheadState.flow.collect { playhead ->
            marker.style.setProperty("left", "${(playhead ?: 0.0) / timeline.endTick * 100}%")
        }
    }
}

/** The label of [stage] in [session], or of a session at rest when `null`. */
private fun stageLabelOf(session: MixSession, stage: MixStage?) = when (stage) {
    null -> "Ready"
    MixStage.Lead -> "Lead-in"
    is MixStage.Capture -> {
        val capture = session.timeline.captures[stage.index]
        "Capture ${stage.index + 1} · ${session.sheet.tracks.first { it.trackId == capture.trackId }.nameOf(capture.notationId)}"
    }
    MixStage.Performance -> "Performance"
}
