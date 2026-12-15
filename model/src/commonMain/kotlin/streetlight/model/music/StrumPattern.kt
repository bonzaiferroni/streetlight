package streetlight.model.music

import kotlinx.serialization.Serializable

/**
 * The strum each measure of a progression repeats, its [strokes] sharing the measure evenly, `null` where the stroke
 * before rings on.
 */
@Serializable
data class StrumPattern(
    val strokes: List<StrumStroke?>,
)

/** The way a hand strums across the strings: down from the lowest, or up from the highest. */
@Serializable
enum class StrumStroke { Down, Up }
