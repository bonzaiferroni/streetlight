package streetlight.model.music

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

/**
 * A mix of the music [musicId] under [name], capturing each of its [items] in turn before the whole music is performed
 * over what they captured. Its latest take is kept as the clip [clipId], overwritten by each new take, and holds the
 * capture stage as well while [isCaptured].
 */
@Serializable
data class Mix(
    val mixId: MixId,
    val musicId: MusicId,
    val name: String,
    val items: List<MixNotation> = emptyList(),
    val isCaptured: Boolean = false,
    val clipId: ClipId? = null,
)

/**
 * The notation [notationId], captured by a [Mix] and played again wherever its track plays it, its tones sounding as a
 * guide while it is captured when [isGuided]. While it [keepsTime], it loops under the captures after it in place of the
 * click.
 */
@Serializable
data class MixNotation(
    val notationId: NotationId,
    val isGuided: Boolean = false,
    val keepsTime: Boolean = false,
)

@JvmInline @Serializable
value class MixId(val value: Uuid) {
    override fun toString() = value.toString()
    companion object { fun random() = MixId(Uuid.random()) }
}
