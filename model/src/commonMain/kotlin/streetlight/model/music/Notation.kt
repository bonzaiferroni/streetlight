package streetlight.model.music

import kampfire.model.Labeled
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.uuid.Uuid

/**
 * The notes of a part of a track, [length] long from its first [downbeat], shown as [name], written
 * [measuresPerLine] measures to a line and played with [articulation] at [dynamic], each none when `null`.
 */
@Serializable
sealed interface Notation: Labeled {
    val notationId: NotationId
    val name: String?
    val downbeat: Beats
    val length: Beats
    val measuresPerLine: Int
    val trackType: TrackType
    val articulation: Articulation? get() = null
    val dynamic: Dynamic? get() = null

    override val label get() = name ?: trackType.label
}

/** The length a note sounds within its value. */
@Serializable
enum class Articulation {
    /** The full value, into the next note. */
    Legato,
    /** The full value less a short release. */
    Normal,
    /** Short and detached, half the value at most. */
    Staccato;

    /** The time a note written [beats] long is held. */
    fun heldOf(beats: Beats) = when (this) {
        Legato -> beats
        Normal -> beats - minOf(RELEASE, Beats(beats.ticks / 2))
        Staccato -> minOf(STACCATO_HELD, Beats(beats.ticks / 2))
    }
}

private val RELEASE = Beats.of(1, 8)
private val STACCATO_HELD = Beats.of(1, 2)

/** The loudness a note is played at, softest first, written as [mark] and struck at [strike] from 0 to 1. */
@Serializable
enum class Dynamic(val mark: String, val strike: Double) {
    Pianissimo("pp", 0.15),
    Piano("p", 0.3),
    MezzoPiano("mp", 0.45),
    MezzoForte("mf", 0.6),
    Forte("f", 0.8),
    Fortissimo("ff", 1.0),
}

/** The identity of a notation or an arrangement of a track. */
@JvmInline @Serializable
value class NotationId(val value: Uuid) {
    override fun toString() = value.toString()
    companion object { fun random() = NotationId(Uuid.random()) }
}

/**
 * The [notations] played in order as [notationId], shown as [name], each a notation or another arrangement, played
 * [repeats] times after [wait] measures of rest, once and at once when they are `null`. An arrangement with a
 * [sectionId] belongs to that section, and plays there alone.
 */
@Serializable
data class Arrangement(
    val notationId: NotationId,
    val name: String,
    val notations: List<NotationId>,
    val repeats: Int? = null,
    val wait: Int? = null,
    val sectionId: SectionId? = null,
)

/** The number of notes of [noteTicks], each of its ticks, that start before [downbeat], which make up a pickup. */
fun pickupCountOf(noteTicks: List<Int>, downbeat: Beats): Int {
    var tick = 0
    return noteTicks.takeWhile { ticks -> (tick < downbeat.ticks).also { tick += ticks } }.size
}

/** Where the last measure of [measure] past this notation's downbeat starts, `null` when it has none. */
internal fun Notation.lastMeasureStartOf(measure: Beats): Int? {
    if (length.ticks <= 0) return null
    return downbeat.ticks + (length.ticks - 1) / measure.ticks * measure.ticks
}
