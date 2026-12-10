package streetlight.web.model

import kampfire.model.reactIn
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.Beats
import streetlight.model.music.Groove
import streetlight.model.music.Music
import streetlight.model.music.MusicSheet
import streetlight.model.music.Notation
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import streetlight.model.music.Progression
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.Stanza
import streetlight.model.music.Track
import streetlight.model.music.TrackId
import streetlight.model.music.lengthOf
import streetlight.model.music.nameOf
import streetlight.model.music.sectionIdsOf
import streetlight.model.music.trackOrNullOf
import streetlight.model.music.withMovedSection
import streetlight.model.music.withAddedNotation
import streetlight.model.music.withClearedSection
import streetlight.model.music.ui.SectionCell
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
    val arrangementsState = trackState.tapOf { it.arrangements }
    val warningsState = sheetState.tapOf { it.warningsOf(trackId) }
    val cellsState = sheetState.tapOf { it.notationCellsOf(trackId) }
    val motifsState = sheetState.tapOf { it.motifsOf(trackId) }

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
        val ticks = sheet.trackOrNullOf(trackId)?.lengthOf(notationId, sheet.music.time)?.ticks ?: 0
        return ticks / sheet.music.time.measure.ticks.toDouble()
    }

    /** Whether the notation or arrangement [notationId] fits within the room the section [sectionId] has left. */
    fun isSectionFit(notationId: NotationId, sectionId: SectionId): Boolean {
        val sheet = sheetState.now
        val track = sheet.trackOrNullOf(trackId) ?: return false
        val length = track.lengthOf(notationId, sheet.music.time) ?: return false
        val played = track.sections[sectionId]?.let { track.lengthOf(it, sheet.music.time) ?: return false }
        val span = sheet.music.lengthOf(sectionId) ?: return false
        return length.ticks + (played?.ticks ?: 0) <= span.ticks
    }
}

fun MusicSheet.warningsOf(trackId: TrackId): List<String> {
    val track = trackOrNullOf(trackId) ?: return emptyList()
    return track.sections.mapNotNull { (sectionId, notationId) ->
        val length = track.lengthOf(notationId, music.time) ?: return@mapNotNull null
        val span = music.lengthOf(sectionId) ?: return@mapNotNull null
        if (length <= span) return@mapNotNull null
        "${track.nameOf(notationId)} runs ${(length.ticks - span.ticks).toBeatsText()} beats past ${music.nameOf(sectionId)}"
    }
}

/** The notation or arrangement [notationId] of a track as it is shown, under its [name], with the [sections] it plays. */
data class NamedNotation(
    val notationId: NotationId,
    val name: String,
    val sections: List<Section>,
)

/** The arrangement [arrangement] as it is shown: the [notations] it plays in order. */
data class NamedArrangement(
    val arrangement: NamedNotation,
    val notations: List<NamedNotation>,
)

/** The [arrangements] of a track, and the [choices] of its notations an arrangement may play. */
data class TrackArrangements(
    val arrangements: List<NamedArrangement> = emptyList(),
    val choices: List<NamedNotation> = emptyList(),
)

private fun namedNotationOf(track: Track, notationId: NotationId, music: Music) = NamedNotation(
    notationId = notationId,
    name = track.nameOf(notationId),
    sections = track.sectionIdsOf(notationId).mapNotNull { sectionId -> music.sections.firstOrNull { it.sectionId == sectionId } },
)

/** The names of this track's notations and arrangements. */
private fun Track.namesOf() = notations.mapNotNull { it.name } + arrangements.map { it.name }

/** This notation named [name]. */
private fun Notation.withName(name: String): Notation = when (this) {
    is Progression -> copy(name = name)
    is Phrase -> copy(name = name)
    is Stanza -> copy(name = name)
    is Groove -> copy(name = name)
}

private fun Int.toBeatsText() = (toDouble() / Beats.TICKS_PER_BEAT).let {
    if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
}
