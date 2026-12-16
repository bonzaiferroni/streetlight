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

/** The strings of a chord a stroke strikes, at [strength] beside a full one, plucked or only brushed for [isBrushed]. */
enum class StrumReach(val strength: Double, val isBrushed: Boolean) {
    Full(1.0, false),
    Low(1.0, false),
    Mid(0.7, true),
    High(0.6, true);

    /** Those of [strings], lowest first, within this reach. */
    fun <T> stringsOf(strings: List<T>) = when (this) {
        Full -> strings
        Low -> strings.take(4)
        Mid -> strings.drop(2).take(2)
        High -> strings.takeLast(2)
    }
}
