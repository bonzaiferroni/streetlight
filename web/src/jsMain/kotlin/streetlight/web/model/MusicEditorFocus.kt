package streetlight.web.model

import streetlight.model.music.ClipId
import streetlight.model.music.NotationId
import streetlight.model.music.Track
import streetlight.model.music.TrackId

/** What the music editor shows in place of its overview, seeded with the track as it stood when focused. */
sealed interface MusicEditorFocus {
    /** The track in focus, or `null` for a focus on the whole music. */
    val trackId: TrackId?
}

/** The reference clip [clipId] of the music, listened to and analyzed, or one yet to record when `null`. */
data class ListenFocus(val clipId: ClipId?) : MusicEditorFocus {
    override val trackId: TrackId? get() = null
}

data class TrackFocus(
    override val trackId: TrackId,
) : MusicEditorFocus

data class NotationFocus(
    override val trackId: TrackId,
    val notationId: NotationId,
) : MusicEditorFocus
