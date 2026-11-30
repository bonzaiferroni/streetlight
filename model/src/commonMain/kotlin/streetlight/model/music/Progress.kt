package streetlight.model.music

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * The takes sung to the study of the notation [notationId] of the track [trackId], or the whole track when `null`,
 * oldest first in [metrics].
 */
@Serializable
data class Progress(
    val trackId: TrackId,
    val notationId: NotationId?,
    val metrics: List<ProgressPoint> = emptyList(),
) {
    /** The drift of the last [RECENT_COUNT] takes on average, or `null` before the first. */
    val recentDrift get() = metrics.takeLast(RECENT_COUNT).takeIf { it.isNotEmpty() }?.let { points ->
        Drift(
            pitch = points.mapNotNull { it.pitch }.takeIf { it.isNotEmpty() }?.average(),
            timing = points.map { it.timing }.average(),
            missed = points.map { it.missed }.average(),
        )
    }
}

/** The drift of a take sung at [time], as in [Drift]. */
@Serializable
data class ProgressPoint(
    val time: Instant,
    val pitch: Double?,
    val timing: Double,
    val missed: Double,
)

/**
 * How far a take strayed from its notes, 0 at best: the semitones off [pitch] and the pulses off [timing] of the notes
 * sung, on average, and the share of notes [missed]. A study of chords alone has no [pitch].
 */
@Serializable
data class Drift(
    val pitch: Double?,
    val timing: Double,
    val missed: Double,
)

/** The takes [Progress.recentDrift] averages. */
const val RECENT_COUNT = 10
