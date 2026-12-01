package streetlight.web.model

import kampfire.model.handledTapOf
import kampfire.model.tapOf
import streetlight.model.music.NotationId
import streetlight.model.music.Study
import streetlight.model.music.nameOf
import streetlight.model.music.notationsOf
import streetlight.model.music.trackOf
import streetlight.model.music.ui.musicSourceOf

/**
 * Resolves the notation or arrangement [notationId] of the track in focus into the notations it plays, each edited by
 * its own [NotationEditor], a notation playing itself alone, and holds its study.
 */
class ArrangementEditor(
    private val notationId: NotationId,
    private val host: MusicHost,
    private val player: MusicPlayer,
) {
    private val trackId = host.readTrack(notationId).trackId
    val trackState = host.sheetState.tapOf { it.trackOf(notationId) }
    val nameState = trackState.tapOf { it.nameOf(notationId) }

    /** Whether [notationId] is an arrangement, rather than a notation playing itself. */
    val isArrangement = trackState.now.arrangements.any { it.notationId == notationId }

    /** The notations the arrangement plays, each once, in the order they first play. */
    val notationIdsState = trackState.tapOf { track ->
        track.notationsOf(notationId).orEmpty().map { it.notationId }.distinct()
    }
    val musicSourceState = host.sheetState.tapOf { it.musicSourceOf(notationId) }
    val timeline = Timeline(musicSourceState.tapOf { source -> source?.let { endSecondsOf(it) }?.takeIf { it > 0 } }, player)
    val studyState = host.studiesState.tapOf { studies -> studies.firstOrNull { it.notationId == notationId } }
    val isActiveStudy = studyState.handledTapOf({ it?.isActive ?: false }) { setIsActiveStudy(it) }

    /** Plays the notes of the whole run as tones, or stops what is playing instead. */
    fun play() = player.toggle(musicSourceState.now?.musicPlanOf(listOf(trackId), emptyMap()))

    private fun setIsActiveStudy(isActive: Boolean) {
        val study = studyState.now ?: Study(trackId, notationId, isActive)
        host.upsert(study.copy(isActive = isActive))
    }
}
