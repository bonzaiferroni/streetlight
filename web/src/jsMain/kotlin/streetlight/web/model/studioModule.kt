package streetlight.web.model

import koala.dom.AppContainer
import streetlight.web.utility.BackgroundWorker
import streetlight.web.utility.bundleUrlOf
import kotlinx.coroutines.CoroutineScope
import streetlight.model.ui.MusicStudioRoute
import org.koin.dsl.module
import kampfire.api.Username
import kampfire.model.Tap
import streetlight.model.music.Beats
import streetlight.model.music.Clip
import streetlight.model.music.Mix
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import streetlight.model.music.TrackId
import streetlight.model.music.MusicId
import streetlight.model.music.MusicStudy
import streetlight.model.music.ui.MusicSource
import streetlight.model.studio.StudioDb

/** The services of the Studio section, one of each, loaded into the app's Koin by [loadStudioModule]. */
val studioModule = module {
    single { StudioAudio(get()) }
    single { ToneSynth() }
    single { MusicPlayer(get(), get(), get()) }
    single { TonePlayer(get(), get()) }
    single { BackgroundWorker(bundleUrlOf(LISTEN_WORKER_FILE)) }
    single<StudioDb> { StudioIdbDb() }
    single { ClipLibrary(get(), get()) }
    single { WaveShelf(get(), get()) }
}

/** Loads [studioModule] into the app's Koin, unless it is loaded. */
fun AppContainer.loadStudioModule() {
    if (isStudioModuleLoaded) return
    koin.loadModules(listOf(studioModule))
    isStudioModuleLoaded = true
}

fun AppContainer.getStudioEditor(scope: CoroutineScope) = StudioEditor(scope, koin.get())

/** The capture of clips of the notation [notationId] of the track [trackId] in [sheetState], or the whole track when `null`. */
fun AppContainer.getClipMic(scope: CoroutineScope, sheetState: Tap<MusicSheet>, trackId: TrackId, notationId: NotationId?) =
    ClipMic(
        scope, sheetState, trackId, notationId,
        koin.get(), koin.get(), koin.get(), koin.get(), koin.get(),
    )

/**
 * The [NoteListener] of the phrase in [phraseState] of the music in [sourceState], within [maxLengthState], snapped as
 * [config] sets.
 */
fun AppContainer.getNoteListener(
    scope: CoroutineScope,
    config: MusicConfig,
    sourceState: Tap<MusicSource?>,
    phraseState: Tap<Phrase?>,
    maxLengthState: Tap<Beats?>,
) = NoteListener(scope, koin.get(), koin.get(), koin.get(), config, sourceState, phraseState, maxLengthState)

fun AppContainer.getMusicEditor(scope: CoroutineScope, host: MusicHost) =
    MusicEditor(scope, host, koin.get(), koin.get(), koin.get())

/** The sharing of the music of [host] by the star [username]. */
fun AppContainer.getMusicShare(scope: CoroutineScope, host: MusicHost, username: Username) =
    MusicShare(scope, host, username, koin.get(), koin.get(), koin.get())

fun AppContainer.getMusicWizard(scope: CoroutineScope) =
    MusicWizard(scope, koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get())

/** The [ListenEditor] of the reference clip in [focus] of the music of [host]. */
fun AppContainer.getListenEditor(scope: CoroutineScope, host: MusicHost, focus: ListenFocus) =
    ListenEditor(scope, host, focus.listenClip, focus.wave, koin.get(), koin.get(), koin.get(), koin.get(), koin.get(), koin.get())

/** The session of [study], with the settings of [config]. */
fun AppContainer.getStudySession(scope: CoroutineScope, study: MusicStudy, initialClips: List<Clip>, config: MusicConfig) =
    StudySession(
        scope, study, initialClips, koin.get(), koin.get(), koin.get(), koin.get<StudioDb>().progress, koin.get<StudioDb>().study, config, koin.get(), koin.get(),
    )

/** The editor of [mix], a mix of [sheet]. */
fun AppContainer.getMixEditor(scope: CoroutineScope, mix: Mix, sheet: MusicSheet) =
    MixEditor(scope, mix, sheet, koin.get<StudioDb>().mix, koin.get())

/** The recording session of [mix], a mix of [sheet], with the settings of [config]. */
fun AppContainer.getMixSession(scope: CoroutineScope, mix: Mix, sheet: MusicSheet, config: MusicConfig) =
    MixSession(scope, mix, sheet, koin.get(), config, koin.get(), koin.get(), koin.get<StudioDb>().mix, koin.get())

/** The editor of the take [clip], sung to the music of [sheet]. */
fun AppContainer.getClipEditor(clip: Clip, sheet: MusicSheet) =
    ClipEditor(clip, sheet, koin.get())

fun AppContainer.getMusicStudio(scope: CoroutineScope, initialRoute: MusicStudioRoute) =
    MusicStudio(scope, initialRoute, koin.get(), koin.get())

private var isStudioModuleLoaded = false
