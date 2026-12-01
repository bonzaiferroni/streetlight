package streetlight.model.music

import kampfire.model.Labeled
import kotlinx.serialization.Serializable

/**
 * The study of the notation [notationId] of the track [trackId], or of the whole track when `null`, listed while
 * [isActive]. Its latest take is kept as the clip [clipId], overwritten by each new take.
 */
@Serializable
data class Study(
    val trackId: TrackId,
    val notationId: NotationId?,
    val isActive: Boolean,
    val clipId: ClipId? = null,
)

data class MusicStudy(
    val study: Study,
    val sheet: MusicSheet,
): Labeled {
    override val label get() = "${sheet.music.name}: $targetLabel"

    /** The name of what the study sings: its notation or arrangement, or its whole track. */
    val targetLabel get() = sheet.trackOf(study.trackId).let { track ->
        study.notationId?.let { track.nameOf(it) } ?: track.label
    }
}
