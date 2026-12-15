package streetlight.web.model

import kampfire.model.handledTapOf
import kampfire.model.tapOf
import streetlight.model.music.NotationId
import streetlight.model.music.Study
import streetlight.model.music.copyTrack
import streetlight.model.music.maxRepeatsOf
import streetlight.model.music.nameOf
import streetlight.model.music.notationsOf
import streetlight.model.music.trackOf
import streetlight.model.music.ui.musicSourceOf

/**
 * Resolves the notation or arrangement [notationId] of the track in focus into the notations it plays, each edited by
 * its own [NotationEditor], a notation playing itself alone, and holds its study and an arrangement's repeats.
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
    val timeline = Timeline(musicSourceState.tapOf { source -> source?.let { notationEndSecondsOf(it) }?.takeIf { it > 0 } }, player)

    /** The times the arrangement plays through, once for a notation. */
    val repeatsState = trackState.handledTapOf({ track ->
        track.arrangements.firstOrNull { it.notationId == notationId }?.repeats ?: 1
    }) { setRepeats(it) }

    /** The repeats the arrangement may take: from one to as many as fit the longest section it fills. */
    val repeatsRangeState = host.sheetState.tapOf { sheet -> 1..(sheet.maxRepeatsOf(notationId) ?: MAX_REPEATS) }
    val studyState = host.studiesState.tapOf { studies -> studies.firstOrNull { it.notationId == notationId } }
    val isActiveStudy = studyState.handledTapOf({ it?.isActive ?: false }) { setIsActiveStudy(it) }

    /** Plays the whole run as tones with the chords accompanying it, or stops what is playing instead. */
    fun play() = player.toggle(musicSourceState.now?.let { source ->
        source.musicPlanOf(listOfNotNull(source.chordTrack?.trackId, trackId), emptyMap())
    })

    private fun setRepeats(repeats: Int) {
        val track = host.readTrack(trackId)
        val arrangements = track.arrangements.map { if (it.notationId == notationId) it.copy(repeats = repeats) else it }
        host.update(track.copyTrack(arrangements = arrangements))
    }

    private fun setIsActiveStudy(isActive: Boolean) {
        val study = studyState.now ?: Study(trackId, notationId, isActive)
        host.upsert(study.copy(isActive = isActive))
    }
}

/** The repeats an arrangement may take when no section measures it. */
private const val MAX_REPEATS = 16
