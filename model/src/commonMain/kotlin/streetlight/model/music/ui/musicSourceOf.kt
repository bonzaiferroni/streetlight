package streetlight.model.music.ui

import streetlight.model.music.Beats
import streetlight.model.music.Groove
import streetlight.model.music.Key
import streetlight.model.music.LyricTrack
import streetlight.model.music.MelodyTrack
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.Passage
import streetlight.model.music.Phrase
import streetlight.model.music.Progression
import streetlight.model.music.SectionId
import streetlight.model.music.Stanza
import streetlight.model.music.StrumPattern
import streetlight.model.music.StrumReach
import streetlight.model.music.StrumStroke
import streetlight.model.music.Track
import streetlight.model.music.synthInstrument
import streetlight.model.music.toMidi
import streetlight.model.music.trackOf

/**
 * The [MusicSource] of [target]. A target with a notation and a section is accompanied by each other track's notation
 * for that section, on the target's grid: tick 0 its first downbeat, and the pickup its own.
 */
fun MusicSheet.musicSourceOf(target: MusicTarget): MusicSource {
    val targetNotationId = target.notationId
    val measureTicks = music.meter.measure.ticks
    // tick 0 is the first downbeat of the target: the notation, or the song
    val targetTicks = targetNotationId?.let { trackOf(it).notationSpansOf(it, measureTicks)?.firstOrNull()?.ticks }
        ?: music.arrangement.sumOf { music.lengthOf(it)?.ticks ?: 0 }
    val measureCount = (targetTicks + measureTicks - 1) / measureTicks
    val trackSources = tracks.mapNotNull { track ->
        if (target.trackId != null && track.trackId != target.trackId) return@mapNotNull null
        val lyrics = tracks.lyricsOf(track)

        val notationSpans: List<NotationSpan>
        val lyricSpans: List<NotationSpan>
        if (targetNotationId == null) {
            notationSpans = songSpansOf(track)
            lyricSpans = lyrics?.let { lyricTrack ->
                songSpansOf(track) { sectionId, spans -> lyricTrack.lyricSpansOf(sectionId, spans, measureTicks) }
            }.orEmpty()
        } else {
            notationSpans = track.notationSpansOf(targetNotationId, measureTicks) ?: return@mapNotNull null
            // the lyrics each section sings to the notation where it first plays there, each from its first downbeat
            lyricSpans = lyrics?.let { lyricTrack ->
                music.arrangement.distinct().flatMap { sectionId ->
                    val sectionSpans = track.sections[sectionId]?.let { track.notationSpansOf(it, measureTicks) }.orEmpty()
                    val targetSpan = sectionSpans.firstOrNull { it.notationId == targetNotationId }
                        ?: return@flatMap emptyList()
                    lyricTrack.lyricSpansOf(sectionId, sectionSpans, measureTicks)
                        .filter { it.start in targetSpan.start until targetSpan.start + targetSpan.ticks }
                        .map { it.copy(start = it.start - targetSpan.start) }
                }
            }.orEmpty()
        }
        val lyricEvents = lyrics?.let { lyricTrack -> lyricSpans.flatMap { lyricTrack.eventsOf(it, music.key, measureTicks) } }.orEmpty()
        val events = notationSpans.flatMap { track.eventsOf(it, music.key, measureTicks) } + lyricEvents
        trackSourceOf(track, notationSpans, events, measureCount)
    }
    // a passage's pickup may open with a rest, which is no event, so its span says where it starts
    val pickupTicks = trackSources.maxOfOrNull { track ->
        maxOf(-(track.events.firstOrNull()?.tick ?: 0), track.notations.maxOfOrNull { it.pickup.ticks - it.start } ?: 0)
    }?.coerceAtLeast(0) ?: 0

    return MusicSource(
        name = music.name,
        target = target,
        pickup = Beats(pickupTicks),
        measureCount = measureCount,
        tracks = trackSources + accompanimentOf(target, pickupTicks, targetTicks, measureCount),
        meter = music.meter,
        key = music.key,
        bpm = music.bpm,
        capo = music.capo,
    )
}

/**
 * The [TrackSource] of [track] playing [notationSpans] as [notationEvents], over a grid of [measureCount] measures after
 * the pickup.
 */
private fun MusicSheet.trackSourceOf(
    track: Track,
    notationSpans: List<NotationSpan>,
    notationEvents: List<NotationEvent>,
    measureCount: Int,
): TrackSource {
    val measureTicks = music.meter.measure.ticks
    val events = notationEvents.sortedBy { it.tick }

    // measure 0 is the pickup, ending at the first downbeat, and each after it ends a measure later
    var eventIndex = 0
    val measures = List(measureCount + 1) { measureIndex ->
        val eventStart = eventIndex
        while (eventIndex < events.size && events[eventIndex].tick < measureIndex * measureTicks) eventIndex++
        MeasureSpan(eventStart, eventIndex)
    }
    val layout = NotationLayout(notationSpans.flatMap { track.linesOf(it, measureTicks) }, staffWindowOf(track.trackId))
    return TrackSource(
        track.trackId, track.name, events, measures, notationSpans, layout, track.trackType, track.capo,
        track.synthInstrument,
    )
}

/**
 * The tracks accompanying [target] where it holds a notation and a section: each other track's notation for the
 * section, but lyrics, its events cut to the target's [pickupTicks] before tick 0 and [targetTicks] after it.
 */
private fun MusicSheet.accompanimentOf(
    target: MusicTarget,
    pickupTicks: Int,
    targetTicks: Int,
    measureCount: Int,
): List<TrackSource> {
    val sectionId = target.sectionId ?: return emptyList()
    target.notationId ?: return emptyList()
    val measureTicks = music.meter.measure.ticks
    return tracks.mapNotNull { track ->
        if (track.trackId == target.trackId || track is LyricTrack) return@mapNotNull null
        val notationId = track.sections[sectionId] ?: return@mapNotNull null
        val spans = track.notationSpansOf(notationId, measureTicks) ?: return@mapNotNull null
        val events = spans.flatMap { track.eventsOf(it, music.key, measureTicks) }.filter { it.tick in -pickupTicks until targetTicks }
        trackSourceOf(track, spans, events, measureCount)
    }
}

/** The [MusicSource] of the notation [notationId], targeted as [targetOf] gives it, `null` when no track holds it. */
fun MusicSheet.musicSourceOf(notationId: NotationId): MusicSource? = targetOf(notationId)?.let { musicSourceOf(it) }

/**
 * Each notation and arrangement [track] plays through the song, placed from its first downbeat, or what [spansOf] makes
 * of the spans of each section, from 0.
 */
private fun MusicSheet.songSpansOf(
    track: Track,
    spansOf: (SectionId, List<NotationSpan>) -> List<NotationSpan> = { _, spans -> spans },
): List<NotationSpan> {
    var sectionStart = 0
    return music.arrangement.flatMap { sectionId ->
        val start = sectionStart
        sectionStart += music.lengthOf(sectionId)?.ticks ?: 0
        val notationId = track.sections[sectionId] ?: return@flatMap emptyList()
        val spans = track.notationSpansOf(notationId, music.meter.measure.ticks).orEmpty()
        spansOf(sectionId, spans).map { it.copy(start = start + it.start, sectionId = sectionId) }
    }
}

/**
 * The lyrics this track sings in section [sectionId] to [spans], a melody's spans there: each notation the melody plays
 * paired in order with one this track plays there, in measures [measureTicks] long, and placed where its partner starts.
 */
private fun LyricTrack.lyricSpansOf(sectionId: SectionId, spans: List<NotationSpan>, measureTicks: Int): List<NotationSpan> {
    val lyricId = sections[sectionId] ?: return emptyList()
    val stanzas = notationSpansOf(lyricId, measureTicks).orEmpty().filter { !it.isArrangement }
    return spans.filter { !it.isArrangement }.zip(stanzas) { span, stanza -> stanza.copy(start = span.start, sectionId = sectionId) }
}

/** The notation [span] plays in this track, or `null` for an arrangement. */
private fun Track.notationOf(span: NotationSpan) =
    notations.firstOrNull { it.notationId == span.notationId }.takeIf { !span.isArrangement }

/**
 * The events [span] plays in this track, its pitches in [key] and its strums over measures [measureTicks] long, none for
 * an arrangement.
 */
private fun Track.eventsOf(span: NotationSpan, key: Key, measureTicks: Int): List<NotationEvent> {
    val notation = notationOf(span) ?: return emptyList()
    val notationId = notation.notationId
    val events = mutableListOf<NotationEvent>()
    var tick = span.start - span.pickup.ticks
    fun addEvent(event: NotationEvent) {
        events.add(event)
        tick += event.beats.ticks
    }
    when (notation) {
        is Phrase -> notation.notes.forEachIndexed { index, note ->
            val held = (note.articulation ?: notation.articulation).heldOf(note.beats)
            addEvent(
                NoteEvent(
                    note.interval?.toMidi(key), tick, note.beats, held, note.articulation, notation.dynamic,
                    notationId, index, span.sectionId,
                ),
            )
        }
        is Progression -> notation.notes.forEachIndexed { index, note ->
            val midis = note.chord?.toMidi(key).orEmpty()
            val strokes = if (note.chord == null) emptyList()
            else strokesOf(notation.strum, tick, note.beats, span.start, measureTicks)
            addEvent(
                ChordEvent(note.chord, midis, strokes, tick, note.beats, notation.dynamic, notationId, index, span.sectionId),
            )
        }
        is Passage -> notation.notes.forEachIndexed { index, note ->
            val held = notation.articulation.heldOf(note.beats)
            val start = span.start + note.start.ticks
            val midi = note.interval.toMidi(key)
            events.add(NoteEvent(midi, start, note.beats, held, null, notation.dynamic, notationId, index, span.sectionId))
        }
        is Stanza -> notation.notes.forEachIndexed { index, note ->
            addEvent(VocalEvent(note.text, tick, note.beats, notationId, index, span.sectionId))
        }
        is Groove -> notation.lanes.forEach { lane ->
            tick = span.start
            lane.beats.forEachIndexed { index, beat ->
                addEvent(DrumEvent(lane.drum, beat.hit, tick, beat.beats, notationId, index, span.sectionId))
            }
        }
    }
    return events
}

/**
 * The strokes of a chord at [tick] for [beats], as [strum] places them in each measure of [measureTicks] from
 * [downbeat], with a stroke down at its start where there is none. A stroke down reaches the low strings at the start of
 * a measure or the chord and the middle ones elsewhere, and a stroke up the high ones. Without a strum, one full stroke
 * down.
 */
private fun strokesOf(strum: StrumPattern?, tick: Int, beats: Beats, downbeat: Int, measureTicks: Int): List<ChordStroke> {
    if (strum == null) return listOf(ChordStroke(tick, StrumStroke.Down, StrumReach.Full))
    val end = tick + beats.ticks
    val slots = strum.strokes
    val measures = (tick - downbeat).floorDiv(measureTicks)..(end - 1 - downbeat).floorDiv(measureTicks)
    val patternStrokes = measures.flatMap { measure ->
        val measureStart = downbeat + measure * measureTicks
        slots.mapIndexedNotNull { slot, stroke -> stroke?.let { measureStart + measureTicks * slot / slots.size to it } }
    }.filter { (start) -> start in tick until end }
    val strokes = if (patternStrokes.firstOrNull()?.first == tick) patternStrokes
    else listOf(tick to StrumStroke.Down) + patternStrokes
    return strokes.map { (start, stroke) ->
        val reach = when {
            stroke == StrumStroke.Up -> StrumReach.High
            start == tick || (start - downbeat).mod(measureTicks) == 0 -> StrumReach.Low
            else -> StrumReach.Mid
        }
        ChordStroke(start, stroke, reach)
    }
}

/** The lines [span] fills in this track, as spans of measures [measureTicks] long, none for an arrangement. */
private fun Track.linesOf(span: NotationSpan, measureTicks: Int): List<MeasureLine> {
    val perLine = notationOf(span)?.measuresPerLine?.coerceAtLeast(1) ?: return emptyList()
    val line = span.measureLineOf(measureTicks)
    // the pickup measure leads the first line, so lines step from the first measure after it
    return (maxOf(line.measureStart, 1) until line.measureEnd step perLine).map { lineStart ->
        MeasureLine(if (lineStart == 1) line.measureStart else lineStart, minOf(lineStart + perLine, line.measureEnd))
    }
}

/**
 * Each time [notationId] or a notation or arrangement it holds starts in this track, from 0, with its wait in measures
 * [measureTicks] long, or `null` when the track does not define it or an arrangement holds itself. [notationId] comes
 * first, spanning the whole.
 */
fun Track.notationSpansOf(notationId: NotationId, measureTicks: Int): List<NotationSpan>? =
    notationSpansOf(notationId, measureTicks, emptySet())

private fun Track.notationSpansOf(notationId: NotationId, measureTicks: Int, visited: Set<NotationId>): List<NotationSpan>? {
    if (notationId in visited) return null
    notations.firstOrNull { it.notationId == notationId }?.let { notation ->
        return listOf(NotationSpan(notationId, notation.label, 0, notation.length.ticks, notation.downbeat, 0))
    }
    val arrangement = arrangements.firstOrNull { it.notationId == notationId } ?: return null
    val held = arrangement.notations.map { notationSpansOf(it, measureTicks, visited + notationId) ?: return null }
    val wait = (arrangement.wait ?: 0) * measureTicks
    var start = wait
    val played = List(arrangement.repeats ?: 1) { held }.flatten().flatMap { heldSpans ->
        heldSpans.map { it.copy(start = start + it.start) }.also { start += heldSpans.first().ticks }
    }
    // the first pickup reaches back through the wait, and before the arrangement only past it
    val pickup = Beats(((played.firstOrNull()?.pickup?.ticks ?: 0) - wait).coerceAtLeast(0))
    val level = (held.maxOfOrNull { it.first().level } ?: 0) + 1
    return listOf(NotationSpan(notationId, arrangement.name, 0, start, pickup, level)) + played
}

/** The lyric track sung to [track] in a song of these tracks: the one it names, or the first when it names none. */
fun List<Track>.lyricsOf(track: Track): LyricTrack? {
    if (track !is MelodyTrack) return null
    val lyricTracks = filterIsInstance<LyricTrack>()
    return if (track.lyricsId == null) lyricTracks.firstOrNull() else lyricTracks.firstOrNull { it.trackId == track.lyricsId }
}