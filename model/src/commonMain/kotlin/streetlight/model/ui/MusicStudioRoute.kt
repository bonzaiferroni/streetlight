package streetlight.model.ui

import kampfire.api.ordinalParamOf
import kampfire.api.paramOf
import kampfire.api.read
import koala.model.PathParse
import koala.model.buildRelativePath
import streetlight.model.music.ClipId
import streetlight.model.music.MixId
import streetlight.model.music.MusicId
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import kotlin.uuid.Uuid

sealed interface MusicStudioRoute: StreetlightRoute {
    override val screen get() = Screen.MusicStudio
    // a change of route is a change within the view
    override val screenKey: Any get() = Screen.MusicStudio
    override val historyKey: Any get() = this
}

data object MusicStudioIndexRoute: MusicStudioRoute {
    override val title get() = "Songs"
}

data class MusicEditorRoute(
    val musicId: MusicId,
    val tab: MusicStudioTab? = null,
): MusicStudioRoute {
    companion object {
        val tabParam = ordinalParamOf<MusicStudioTab>("tab")
    }

    override val title get() = "Song"
    override val historyKey get() = musicId
    override fun toRelativePath() = buildRelativePath(listOf(MUSIC_NODE, musicId.toString())) {
        writeParam(tabParam, tab)
    }
}

data class MusicStudyRoute(
    val trackId: TrackId,
    val notationId: NotationId? = null,
): MusicStudioRoute {
    companion object {
        val notationParam = paramOf(
            key = "notation",
            toValue = { text -> Uuid.parseOrNull(text)?.let { NotationId(it) } },
            toString = { it?.toString() ?: error("notation param not found") },
        )
    }

    override val title get() = "Study"
    override fun toRelativePath() = buildRelativePath(listOf(STUDY_NODE, trackId.toString())) {
        writeParam(notationParam, notationId)
    }
}

data class MusicClipRoute(
    val clipId: ClipId,
): MusicStudioRoute {
    override val title get() = "Clip"
    override fun toRelativePath() = buildRelativePath(listOf(CLIP_NODE, clipId.toString()))
}

data class MusicMixRoute(
    val mixId: MixId,
    val tab: MixTab? = null,
): MusicStudioRoute {
    companion object {
        val tabParam = ordinalParamOf<MixTab>("tab")
    }

    override val title get() = "Mix"
    override val historyKey get() = mixId
    override fun toRelativePath() = buildRelativePath(listOf(MIX_NODE, mixId.toString())) {
        writeParam(tabParam, tab)
    }
}

/** The wizard that makes a music from a take of it, on its music [musicId] once named, `null` before. */
data class MusicWizardRoute(
    val musicId: MusicId? = null,
): MusicStudioRoute {
    override val title get() = "Wizard"
    // the music named on the way takes the place of the route without one, and the wizard stays as it is
    override val historyKey: Any get() = WIZARD_NODE
    override fun toRelativePath() = buildRelativePath(listOfNotNull(WIZARD_NODE, musicId?.toString()))
}

val parseMusicStudioRoute = PathParse(listOf(MUSIC_NODE, STUDY_NODE, CLIP_NODE, MIX_NODE, WIZARD_NODE)) { nodes ->
    val id = nodes.takeSegment(2)?.let { Uuid.parseOrNull(it) }
    when {
        nodes.getOrNull(1) == WIZARD_NODE -> MusicWizardRoute(id?.let { MusicId(it) })
        id == null -> MusicStudioIndexRoute
        nodes[1] == MUSIC_NODE -> MusicEditorRoute(MusicId(id), read(MusicEditorRoute.tabParam))
        nodes[1] == STUDY_NODE -> MusicStudyRoute(TrackId(id), read(MusicStudyRoute.notationParam))
        nodes[1] == CLIP_NODE -> MusicClipRoute(ClipId(id))
        nodes[1] == MIX_NODE -> MusicMixRoute(MixId(id), read(MusicMixRoute.tabParam))
        else -> MusicStudioIndexRoute
    }
}

private const val MUSIC_NODE = "music"
private const val STUDY_NODE = "study"
private const val CLIP_NODE = "clip"
private const val MIX_NODE = "mix"
private const val WIZARD_NODE = "wizard"
