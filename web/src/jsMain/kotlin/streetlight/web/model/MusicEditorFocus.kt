package streetlight.web.model

import streetlight.model.music.ListenClip
import streetlight.model.music.NotationId
import streetlight.model.music.Track
import streetlight.model.music.TrackId

/** What the music editor shows in place of its overview, seeded with the track as it stood when focused. */
sealed interface MusicEditorFocus {
    /** The track in focus, or `null` for a focus on the whole music. */
    val trackId: TrackId?
}

/** The reference clip [listenClip] of the music, listened to and analyzed, holding [wave], or none yet when `null`. */
data class ListenFocus(val listenClip: ListenClip, val wave: Wave? = null) : MusicEditorFocus {
    override val trackId: TrackId? get() = null
}

data class TrackFocus(
    override val trackId: TrackId,
) : MusicEditorFocus

data class NotationFocus(
    override val trackId: TrackId,
    val notationId: NotationId,
) : MusicEditorFocus
