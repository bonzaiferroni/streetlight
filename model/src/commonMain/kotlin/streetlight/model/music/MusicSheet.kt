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
    val waitTicks = (arrangement.wait ?: 0) * music.meter.measure.ticks
    val length = track.lengthOf(notationId, music.meter)?.ticks ?: return null
    val passTicks = (length - waitTicks) / (arrangement.repeats ?: 1)
    val sectionTicks = track.sections.filterValues { it == notationId }.keys
        .mapNotNull { music.lengthOf(it)?.ticks }.maxOrNull()
    if (sectionTicks == null || passTicks <= 0) return null
    return ((sectionTicks - waitTicks) / passTicks).coerceAtLeast(1)
}

/**
 * The longest [notationId] may grow while every section its track plays it in still holds what plays there, the
 * shortest such cap, or `null` when it plays in no section. A notation played several times through a section, by an
 * arrangement's parts or repeats, grows by that many times its own growth there.
 */
fun MusicSheet.maxLengthOf(notationId: NotationId): Beats? {
    val track = trackOrNullOf(notationId) ?: return null
    val length = track.lengthOf(notationId, music.meter) ?: return null
    return track.sections.mapNotNull { (sectionId, played) ->
        val plays = track.playsOf(notationId, played, emptySet()).takeIf { it > 0 } ?: return@mapNotNull null
        val span = music.lengthOf(sectionId) ?: return@mapNotNull null
        val used = track.lengthOf(played, music.meter) ?: return@mapNotNull null
        Beats(length.ticks + (span.ticks - used.ticks) / plays)
    }.minByOrNull { it.ticks }
}

/** How many times [notationId] plays through one pass of [played] in this track, counting arrangements' repeats. */
private fun Track.playsOf(notationId: NotationId, played: NotationId, visited: Set<NotationId>): Int {
    if (played == notationId) return 1
    if (played in visited) return 0
    val arrangement = arrangements.firstOrNull { it.notationId == played } ?: return 0
    return (arrangement.repeats ?: 1) * arrangement.notations.sumOf { playsOf(notationId, it, visited + played) }
}
