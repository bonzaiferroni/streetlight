package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.storeOf
import kampfire.model.tapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.ListenClip
import streetlight.model.music.LyricTrack
import streetlight.model.music.MelodyInstrument
import streetlight.model.music.MelodyTrack
import streetlight.model.music.Music
import streetlight.model.music.NotationId
import streetlight.model.music.PolyInstrument
import streetlight.model.music.PolyTrack
import streetlight.model.music.emptyNotationOf
import streetlight.model.music.withNotation
import streetlight.model.music.withoutNotation
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.Track
import streetlight.model.music.TrackId
import streetlight.model.music.TrackType
import streetlight.model.music.copyTrack
import streetlight.model.music.emptyTrackOf
import streetlight.model.music.freeTrackNameOf
import streetlight.model.music.nextNotationName
import streetlight.model.music.ui.getMusicTable
import streetlight.model.studio.StudioDb
import streetlight.model.music.analysis.ListenProblem
import kotlin.time.Clock

class MusicEditor(
    private val scope: CoroutineScope,
    private val host: MusicHost,
    private val db: StudioDb,
    private val clipLibrary: ClipLibrary,
    private val messenger: Messenger,
) {
    private val state = storeOf(MusicEditorState())

    val focusState = state.tapOf { it.focus }

    val sheetState = host.sheetState
    val musicState = sheetState.tapOf { it.music }
    val tableState = sheetState.tapOf { it.getMusicTable() }
    val sectionsState = musicState.tapOf { it.sections }
    val arrangementState = musicState.tapOf { music ->
        music.arrangement.mapNotNull { sectionId -> music.sections.firstOrNull { it.sectionId == sectionId} }
    }
    val tracksState = sheetState.tapOf { it.tracks }
    val lyricTracksState = tracksState.tapOf { it.filterIsInstance<LyricTrack>() }

    /** The clips bound to the music as references to listen to, oldest first. */
    val referenceClipsState = state.tapOf { it.referenceClips }

    init {
        scope.launch {
            db.listenClip.flowListenClips(musicState.now.musicId)
                .combine(db.clip.flowClips()) { listenClips, clips ->
                    val clipsById = clips.associateBy { it.clipId }
                    listenClips.sortedBy { it.recordedAt }.mapNotNull { clipsById[it.clipId] }
                }
                .collect { clips -> state.update { it.copy(referenceClips = clips) } }
        }
    }

    /** Brings a new reference clip into focus, yet to record. */
    fun newReference() = setFocus(ListenFocus(ListenClip(musicState.now.musicId, ClipId.random(), Clock.System.now())))

    /** Brings the reference clip [clipId] into focus once it and its audio are read. */
    fun openReference(clipId: ClipId) {
        scope.launch {
            val listenClip = db.listenClip.flowListenClip(clipId).first()
                ?: return@launch messenger.deliver(ListenProblem.noClip)
            val wave = clipLibrary.readWave(clipId) ?: return@launch messenger.deliver(ListenProblem.noAudio)
            setFocus(ListenFocus(listenClip, wave))
        }
    }

    fun removeReferenceClip(clipId: ClipId) {
        scope.launch { clipLibrary.removeClip(clipId) }
    }

    fun readTrack(trackId: TrackId) = tracksState.now.firstOrNull { it.trackId == trackId }

    fun setFocus(focus: MusicEditorFocus?) = state.update { it.copy(focus = focus) }

    fun addTrack(trackType: TrackType) {
        val sheet = sheetState.now
        val track = emptyTrackOf(trackType, sheet.music.musicId, sheet.tracks.newTrackName(trackType.name))
        host.add(track)
        state.update { it.copy(focus = TrackFocus(track.trackId)) }
    }

    /**
     * Gives the track [trackId] the name [name], or the next one free, and [capo]; a melody is sung with [lyrics] and
     * sounded by [melodyInstrument], and a poly track by [polyInstrument], each keeping its instrument when `null`.
     */
    fun editTrack(
        trackId: TrackId,
        name: String,
        capo: Int?,
        lyrics: TrackId?,
        melodyInstrument: MelodyInstrument?,
        polyInstrument: PolyInstrument?,
    ) {
        val tracks = tracksState.now
        val trackNow = tracks.firstOrNull { it.trackId == trackId } ?: return
        val base = name.trim().takeIf { it.isNotEmpty() && it != trackNow.name }
        val freeName = base?.let { tracks.filter { it.trackId != trackId }.newTrackName(it) } ?: trackNow.name
        val track = when (val named = trackNow.copyTrack(name = freeName, capo = capo)) {
            is MelodyTrack -> named.copy(lyricsId = lyrics, instrument = melodyInstrument ?: named.instrument)
            is PolyTrack -> named.copy(instrument = polyInstrument ?: named.instrument)
            else -> named
        }
        host.update(track)
    }

    /**
     * Adds an empty notation to the track [trackId] and opens it, unnamed while the track has no unnamed notation, else
     * named as the next free part.
     */
    fun addNotation(trackId: TrackId) {
        val track = readTrack(trackId) ?: return
        val notation = track.emptyNotationOf(NotationId.random(), track.nextNotationName())
        host.update(track.withNotation(notation))
        state.update { it.copy(focus = NotationFocus(trackId, notation.notationId)) }
    }

    /** Removes the notation or arrangement [notationId] from the track [trackId], with the sections it played, closing its card. */
    fun removeNotation(trackId: TrackId, notationId: NotationId) {
        val track = readTrack(trackId) ?: return
        host.update(track.withoutNotation(notationId))
        state.update { if ((it.focus as? NotationFocus)?.notationId == notationId) it.copy(focus = null) else it }
    }

    fun removeTrack(trackId: TrackId) {
        state.update { if (it.focus?.trackId == trackId) it.copy(focus = null) else it }
        host.remove(trackId)
    }

    fun setTrackOrder(tracks: List<Track>) {
        val trackOrder = tracks.map { it.trackId }
        val music = musicState.now.copy(trackOrder = trackOrder)
        host.update(music)
    }

    fun addSection(name: String, measures: Int): Boolean {
        val sectionName = name.trim().takeIf { it.isNotEmpty() && ',' !in it } ?: return false
        if (measures < 1) return false
        val musicNow = musicState.now
        val section = musicNow.sectionOf(sectionName) ?: Section(SectionId.random(), sectionName, measures)
        val sections = if (section in musicNow.sections) musicNow.sections else musicNow.sections + section
        val music = musicNow.copy(sections = sections, arrangement = musicNow.arrangement + section.sectionId)
        host.update(music)
        return true
    }

    fun editSection(sectionId: SectionId, name: String, measures: Int) {
        val musicNow = musicState.now
        val sectionsNow = musicNow.sections.filter { it.sectionId != sectionId }.mapTo(mutableSetOf()) { it.name }
        val base = name.trim().takeIf { it.isNotEmpty() && ',' !in it }
        val sections = musicNow.sections.map { section ->
            if (section.sectionId != sectionId) return@map section
            val freeName = base?.let { generateSequence(1) { it + 1 }.map { n -> if (n == 1) base else "$base $n" }.first { it !in sectionsNow } }
            section.copy(name = freeName ?: section.name, measures = measures.takeIf { it >= 1 } ?: section.measures)
        }
        host.update(musicNow.copy(sections = sections))
        val sectionName = sections.firstOrNull { it.sectionId == sectionId }?.name ?: return
        tracksState.now.forEach { track ->
            if (track.arrangements.none { it.sectionId == sectionId && it.name != sectionName }) return@forEach
            val arrangements = track.arrangements.map { if (it.sectionId == sectionId) it.copy(name = sectionName) else it }
            host.update(track.copyTrack(arrangements = arrangements))
        }
    }

    /** Sets the sections every track follows, in order. */
    fun setMusicArrangement(arrangement: List<SectionId>) {
        host.update(musicState.now.copy(arrangement = arrangement))
    }

    fun setMusic(music: Music) {
        host.update(music)
    }
}

data class MusicEditorState(
    val focus: MusicEditorFocus? = null,
    val referenceClips: List<Clip> = emptyList(),
)

/** [base], or [base] with the first number from 2 that no track of these holds. */
private fun List<Track>.newTrackName(base: String) = freeTrackNameOf(base, mapTo(mutableSetOf()) { it.name })
