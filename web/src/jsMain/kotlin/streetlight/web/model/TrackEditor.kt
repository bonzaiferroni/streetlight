package streetlight.web.model

import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.Beats
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.SectionId
import streetlight.model.music.TrackId
import streetlight.model.music.emptyNotationOf
import streetlight.model.music.nextNotationName
import streetlight.model.music.lengthOf
import streetlight.model.music.nameOf
import streetlight.model.music.trackOrNullOf
import streetlight.model.music.withAddedNotation
import streetlight.model.music.withClearedSection
import streetlight.model.music.withMovedSection
import streetlight.model.music.withNotation
import streetlight.model.music.withoutNotation
import streetlight.model.music.ui.motifsOf
import streetlight.model.music.ui.notationCellsOf

class TrackEditor(
    scope: CoroutineScope,
    private val trackId: TrackId,
    private val host: MusicHost,
) {
    val sheetState = host.sheetState
    val trackState = host.trackStateOf(trackId)
    val notationsState = trackState.tapOf { it.notations }
    val arrangementsState = trackState.tapOf { track -> track.arrangements.filter { it.sectionId == null } }
    val warningsState = sheetState.tapOf { it.warningsOf(trackId) }
    val cellsState = sheetState.tapOf { it.notationCellsOf(trackId) }
    val motifsState = sheetState.tapOf { it.motifsOf(trackId) }

    /** Adds an empty notation to the track, unnamed while it has no unnamed notation, and returns its id. */
    fun addNotation(): NotationId {
        val track = host.readTrack(trackId)
        val notation = track.emptyNotationOf(NotationId.random(), track.nextNotationName())
        host.update(track.withNotation(notation))
        return notation.notationId
    }

    /** Removes the notation or arrangement [notationId], with the sections it played. */
    fun removeNotation(notationId: NotationId) = host.update(host.readTrack(trackId).withoutNotation(notationId))

    /** Plays [notationId] for the section [sectionId], after what it plays there already. */
    fun addSectionNotation(sectionId: SectionId, notationId: NotationId) {
        val section = host.musicState.now.sections.firstOrNull { it.sectionId == sectionId } ?: return
        host.update(host.readTrack(trackId).withAddedNotation(section, notationId))
    }

    fun clearSection(sectionId: SectionId) = host.update(host.readTrack(trackId).withClearedSection(sectionId))

    /** Moves what the section [from] plays to the section [to] while it plays nothing. */
    fun moveSection(from: SectionId, to: SectionId) {
        val section = host.musicState.now.sections.firstOrNull { it.sectionId == to } ?: return
        host.update(host.readTrack(trackId).withMovedSection(from, section))
    }

    /** The length of the notation or arrangement [notationId] in measures, 0 when it cannot be resolved. */
    fun measuresOf(notationId: NotationId): Double {
        val sheet = sheetState.now
        val ticks = sheet.trackOrNullOf(trackId)?.lengthOf(notationId, sheet.music.meter)?.ticks ?: 0
        return ticks / sheet.music.meter.measure.ticks.toDouble()
    }

    /** Whether the notation or arrangement [notationId] fits within the room the section [sectionId] has left. */
    fun isSectionFit(notationId: NotationId, sectionId: SectionId): Boolean {
        val sheet = sheetState.now
        val track = sheet.trackOrNullOf(trackId) ?: return false
        val length = track.lengthOf(notationId, sheet.music.meter) ?: return false
        val played = track.sections[sectionId]?.let { track.lengthOf(it, sheet.music.meter) ?: return false }
        val span = sheet.music.lengthOf(sectionId) ?: return false
        return length.ticks + (played?.ticks ?: 0) <= span.ticks
    }
}

fun MusicSheet.warningsOf(trackId: TrackId): List<String> {
    val track = trackOrNullOf(trackId) ?: return emptyList()
    return track.sections.mapNotNull { (sectionId, notationId) ->
        val length = track.lengthOf(notationId, music.meter) ?: return@mapNotNull null
        val span = music.lengthOf(sectionId) ?: return@mapNotNull null
        if (length <= span) return@mapNotNull null
        "${track.nameOf(notationId)} runs ${(length.ticks - span.ticks).toBeatsText()} beats past ${music.nameOf(sectionId)}"
    }
}

private fun Int.toBeatsText() = (toDouble() / Beats.TICKS_PER_BEAT).let {
    if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
}
