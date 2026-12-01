package streetlight.model.music

/** The [music] with its [tracks], in its track order, as it is edited, played and exported whole. */
data class MusicSheet(
    val music: Music,
    val tracks: List<Track>,
)

fun MusicSheet.trackOrNullOf(notationId: NotationId) = tracks.firstOrNull { track ->
    track.notations.any { it.notationId == notationId } || track.arrangements.any { it.notationId == notationId }
}

fun MusicSheet.trackOrNullOf(trackId: TrackId) = tracks.firstOrNull { it.trackId == trackId }

fun MusicSheet.trackOf(trackId: TrackId) = trackOrNullOf(trackId) ?: error("track not found")

fun MusicSheet.trackOf(notationId: NotationId) = trackOrNullOf(notationId) ?: error("track not found")

fun MusicSheet.notationOrNullOf(notationId: NotationId) =
    tracks.firstNotNullOfOrNull { tracks -> tracks.notations.firstOrNull { it.notationId == notationId } }

fun MusicSheet.notationOf(notationId: NotationId) = notationOrNullOf(notationId) ?: error("notation not found")

/**
 * The most passes of the arrangement [notationId] that fit after its wait in the longest section its track fills with
 * it, at least one, or `null` when it is no arrangement or fills no section.
 */
fun MusicSheet.maxRepeatsOf(notationId: NotationId): Int? {
    val track = trackOrNullOf(notationId) ?: return null
    val arrangement = track.arrangements.firstOrNull { it.notationId == notationId } ?: return null
    val waitTicks = (arrangement.wait ?: 0) * music.time.measure.ticks
    val length = track.lengthOf(notationId, music.time)?.ticks ?: return null
    val passTicks = (length - waitTicks) / (arrangement.repeats ?: 1)
    val sectionTicks = track.sections.filterValues { it == notationId }.keys
        .mapNotNull { music.lengthOf(it)?.ticks }.maxOrNull()
    if (sectionTicks == null || passTicks <= 0) return null
    return ((sectionTicks - waitTicks) / passTicks).coerceAtLeast(1)
}
