package streetlight.web.view

import streetlight.web.dom.component.confirmPopover

import kampfire.model.storeOf
import koala.SvgFile
import koala.dom.RouteScope
import koala.dom.ViewScope
import koala.dom.component.*
import koala.dom.layout.flowBlock
import koala.dom.layout.itemsBlock
import koala.dom.flowModifier
import kampfire.model.tapOf
import koala.dom.routeBlock
import koala.model.IconAction
import koala.model.MenuAction
import koala.model.NullContent
import koala.modifier.*
import koala.page.Id
import streetlight.model.music.MusicId
import streetlight.model.ui.MixTab
import streetlight.model.ui.MusicEditorRoute
import streetlight.model.ui.MusicMixRoute
import streetlight.model.ui.MusicStudioIndexRoute
import streetlight.model.ui.MusicStudioRoute
import streetlight.model.ui.MusicWizardRoute
import streetlight.model.ui.MusicStudyRoute
import streetlight.model.ui.MusicStudioTab
import streetlight.web.dom.layout.actionMenu
import streetlight.web.dom.layout.actionRow
import streetlight.web.dom.layout.actionSection
import streetlight.web.dom.layout.mainBody
import streetlight.web.dom.layout.topSection
import streetlight.web.model.MusicEditor
import streetlight.web.model.MusicStudio
import streetlight.web.model.MusicStudioFocus
import streetlight.web.model.MusicPlayer
import streetlight.web.model.exportMidi
import streetlight.web.model.exportOgg
import koala.component.heading6
import streetlight.web.model.getMusicStudio
import streetlight.web.model.portal
import streetlight.web.utility.setTitle
import web.dom.document
import kotlin.uuid.Uuid
import kampfire.model.toDataOr
import koala.dom.layout.lazyTabs
import koala.dom.layout.lazyTransTabs
import koala.dom.layout.transTabs
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import streetlight.model.music.MusicSheet
import streetlight.model.studio.StudioDb
import streetlight.web.model.LaneEditor
import streetlight.web.model.MusicConfig
import streetlight.web.model.MusicHost
import streetlight.web.model.WaveShelf
import streetlight.web.model.toaster
import streetlight.web.utility.pickFile
import web.blob.text
import web.window.window

/** Renders the music studio: the music the route names, or the kept musics when it names none that is kept. */
context(route: MusicStudioRoute)
fun ViewScope.musicStudioScreen() {
    val model = app.getMusicStudio(contentScope, route)
    val config = MusicConfig(contentScope)
    val player = app.get<MusicPlayer>()
    val db = app.get<StudioDb>()
    val waveShelf = app.get<WaveShelf>()
    // the studio's colors carry meaning, which the page's lights would tint
    // dimLights()
    // onDispose { applyTheme(null) }
    // a change of music keeps the view, so the routes that follow reach it here
    launchEffect("musicStudioScreen > route") {
        portal.routeFlowOf<MusicStudioRoute>()
            .distinctUntilChangedBy { it.historyKey }
            .collect { next ->
                model.setFocus(next)
                document.setTitle(next)
            }
    }
    context(model, player, config, db, waveShelf) {
        mainBody("Music", "Studio", "musicStudioScreen.kt", MusicStudioIndexRoute) {
            flowBlock(model.focusState, modify(Transitioner)) { focus ->
                when (focus) {
                    null -> column {
                        studyList()
                        mixList()
                        musicList()
                    }
                    is MusicStudioFocus.Music -> musicFocus(focus.sheet, focus.studies)
                    is MusicStudioFocus.Study -> studyFocus(focus.musicStudy, focus.clips)
                    is MusicStudioFocus.Clip -> clipFocus(focus.clip, focus.sheet)
                    is MusicStudioFocus.Mix -> mixFocus(focus.mix, focus.sheet)
                    MusicStudioFocus.Wizard -> musicWizardFocus()
                }
                // a focus is a route of its own, so it lands where the route was left
                val state = portal.stateNow
                if (!state.isInitialRoute) window.scrollTo(0.0, state.initialScrollY)
            }
        }
    }
}

fun RouteScope.viewMusicStudioRoute() {
    routeBlock<MusicStudioRoute, NullContent> {
        musicStudioScreen()
    }
}

/**
 * A popover with [id] holding the style notation is written in, the view it is shown in and whether lyrics show, above
 * the formats the music of [host] exports to, with its bound clips.
 */
context(config: MusicConfig)
fun ViewScope.songSettingsPopover(id: Id) {
    popover(id) { popover ->
        column(Padding(2)) {
            musicConfigMenu()
            // musicExportMenu(popover) { host.sheetState.now }
        }
    }
}

context(config: MusicConfig)
fun ViewScope.musicConfigMenu() {
    dropMenu(config.notationStyleState)
    dropMenu(config.notationViewState)
    dropMenu(config.pitchSnapState)
    dropMenu(config.timeSnapState)
    switch("Lyrics", config.isLyricsShownState)
    switch("Click", config.isClickOnState)
}

context(model: MusicStudio, player: MusicPlayer, waveShelf: WaveShelf)
fun ViewScope.musicExportMenu(popover: PopoverHandle, readSheet: () -> MusicSheet) {
    filigree { heading6("export") }
    actionMenu(listOf(
        MenuAction("Markdown") {
            popover.close()
            contentScope.launch { model.exportMarkdown(readSheet()) }
        },
        MenuAction("MIDI") {
            readSheet().exportMidi()
            popover.close()
        },
        MenuAction("Ogg") {
            popover.close()
            contentScope.launch {
                val sheet = readSheet()
                exportOgg(player, sheet, waveShelf.musicWavesOf(sheet)).toDataOr(toaster) { return@launch }
            }
        },
    ))
}

/** The traveler key of the name of the music [musicId], shared by its row and its heading. */
fun musicTravelKey(musicId: MusicId) = "music-$musicId"

context(model: MusicStudio)
private fun ViewScope.musicList() {
    val newId = Id(Uuid.random().toString())
    newSongPopover(newId)
    actionSection(
        label = "Songs",
        // the wizard opens out of this button and folds back into it
        icons = listOf(IconAction(SvgFile.Plus.small, "New", launcher(WIZARD_KEY), config = { setPopoverTarget(newId, true) }) { }),
    ) {
        itemsBlock(model.songsState, Transitioner, gapRems = null) { songMusic ->
            val musicId = songMusic.music.musicId
            val removeId = Id(Uuid.random().toString())
            confirmPopover(removeId, "Remove ${songMusic.music.name}?", "Remove") { model.remove(songMusic) }
            actionRow(
                label = songMusic.music.name,
                route = MusicEditorRoute(musicId),
                actions = listOf(
                    MenuAction("Remove", config = { setPopoverTarget(removeId, true) }) { },
                ),
                labelMod = travel(musicTravelKey(musicId)),
            )
        }
        textBlock("No songs yet.", modify(TextAlignCenter, Italic, TextSmall, OpacityHigh))
            .flowModifier(model.songsState.tapOf { it.isNotEmpty() }, DisplayNone, contentScope)
    }
}

context(model: MusicStudio)
private fun ViewScope.studyList() {
    actionSection(label = "Studies") {
        itemsBlock(model.studiesState, Transitioner, gapRems = null) { study ->
            actionRow(
                label = study.label,
                route = MusicStudyRoute(study.study.trackId, study.study.notationId),
                labelMod = travel(studyTravelKey(study.study)),
            )
        }
    }
}

context(model: MusicStudio)
private fun ViewScope.mixList() {
    val newId = Id(Uuid.random().toString())
    newMixPopover(newId)
    actionSection(
        label = "Mixes",
        icons = listOf(IconAction(SvgFile.Plus.small, "New", config = { setPopoverTarget(newId, true) }) { }),
    ) {
        itemsBlock(model.mixesState, Transitioner, gapRems = null) { mix ->
            val removeId = Id(Uuid.random().toString())
            confirmPopover(removeId, "Remove ${mix.name}?", "Remove") { model.removeMix(mix.mixId) }
            actionRow(
                label = mix.name,
                route = MusicMixRoute(mix.mixId),
                actions = listOf(MenuAction("Remove", config = { setPopoverTarget(removeId, true) }) { }),
            )
        }
    }
}

/** A popover with [id] listing the kept musics, each opening a new mix of it on its compose tab. */
context(model: MusicStudio)
private fun ViewScope.newMixPopover(id: Id) {
    popover(id) { popover ->
        flowBlock(model.songsState) { songs ->
            actionMenu(songs.map { songMusic ->
                MenuAction(songMusic.music.name) {
                    popover.close()
                    contentScope.launch { portal.go(MusicMixRoute(model.createMix(songMusic.music), MixTab.Compose)) }
                }
            })
        }
    }
}

/**
 * Asks the viewer for a markdown file, stores the song it holds and opens its music, or toasts its problem. A song read
 * only in part says so.
 */
context(model: MusicStudio)
private fun ViewScope.importSong() = pickFile(MARKDOWN_ACCEPT) { file ->
    contentScope.launch {
        val read = model.importSong(file.text(), file.name).toDataOr(toaster) { return@launch }
        if (!read.isComplete) toaster.deliver("Some of the song could not be read")
        portal.go(MusicEditorRoute(read.sheet.music.musicId))
    }
}

/**
 * A popover with [id] holding fields for a new song's title and its artist, if any, a button that creates it, one that
 * imports a song instead, and one that opens the wizard.
 */
context(model: MusicStudio)
private fun ViewScope.newSongPopover(id: Id) {
    popover(id) { popover ->
        val titleState = storeOf("")
        val artistState = storeOf("")
        val save = save@{
            val title = titleState.now.takeIf { it.isNotBlank() }?.trim() ?: return@save
            val artist = artistState.now.trim()
            titleState.set("")
            artistState.set("")
            popover.close()
            contentScope.launch { portal.go(MusicEditorRoute(model.create(title, artist))) }
        }
        column(modify(Padding(2))) {
            textField(titleState, "title", onEnterSubmit = save)
            textField(artistState, "artist", onEnterSubmit = save)
            row(modify(AlignItemsCenter)) {
                button("New", save)
                button("Import", {
                    popover.close()
                    importSong()
                })
                button("Wizard", {
                    popover.close()
                    portal.go(MusicWizardRoute)
                }, Gold, flair = SvgFile.Wand)
            }
        }
    }
}

private const val MARKDOWN_ACCEPT = ".md,text/markdown"
