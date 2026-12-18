package streetlight.model.music.analysis

import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.ChordNote
import streetlight.model.music.ChordTrack
import streetlight.model.music.Chroma
import streetlight.model.music.Drum
import streetlight.model.music.DrumBeat
import streetlight.model.music.DrumHit
import streetlight.model.music.DrumLane
import streetlight.model.music.DrumTrack
import streetlight.model.music.Groove
import streetlight.model.music.Interval
import streetlight.model.music.MelodyNote
import streetlight.model.music.MelodyTrack
import streetlight.model.music.MelodyInstrument
import streetlight.model.music.Music
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import streetlight.model.music.Progression
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.TrackId

/**
 * A sheet of [music] with the sections [analysis] heard in place of its sections and arrangement, and a track for each
 * of the chords, the melody, the bass line and the drums in [tracks], playing what was heard in each, or `null` before
 * the analysis hears sections. A section's drums are its groove, played through each of its bars. A section where a track
 * heard nothing is left out of it, and a track that heard nothing anywhere is not made. Repeats of a
 * group that last as many bars share a section, named by its role, as `Verse`; another of the same role is a section
 * of its own, as `Verse 2`. A chord pushed onto the last beat of a bar is written on the downbeat it carries into.
 */
fun heardSheetOf(music: Music, analysis: ListenAnalysis, tracks: ExpectedTracks): MusicSheet? {
    val grid = analysis.beatGrid ?: return null
    if (analysis.sections.isEmpty()) return null
    val heard = analysis.sections.map { HeardSection(it, grid) }
    val shapes = heard.map { it.shape }.distinct()
    val sections = shapes.map { shape ->
        val number = shapes.filter { it.role == shape.role }.indexOf(shape) + 1
        val name = if (number == 1) shape.role.name else "${shape.role.name} $number"
        Section(SectionId.random(), name, shape.measures)
    }
    val sectionOf = { section: HeardSection -> sections[shapes.indexOf(section.shape)] }
    val firsts = sections.associateWith { section -> heard.first { sectionOf(it) == section } }
    val chordTrack = if (!tracks.chords || analysis.chords.size < grid.beatSeconds.size) null else {
        val chords = onDownbeats(analysis.chords, grid)
        val progressions = sections.associateWith { section ->
            val first = firsts.getValue(section)
            Progression(
                notationId = NotationId.random(),
                name = section.name,
                notes = notesOf(chords.subList(first.clip.startBeat, first.clip.endBeat), music, grid),
                downbeat = grid.meter.beat * first.pickupBeats,
            )
        }
        ChordTrack(
            trackId = TrackId.random(),
            musicId = music.musicId,
            name = "Chords",
            notations = progressions.values.toList(),
            arrangements = emptyList(),
            sections = progressions.entries.associate { (section, progression) -> section.sectionId to progression.notationId },
        )
    }
    val lineTrackOf = { notes: List<HeardNote>, name: String, instrument: MelodyInstrument ->
        val phrases = sections.associateWith { section ->
            val first = firsts.getValue(section)
            Phrase(
                notationId = NotationId.random(),
                name = section.name,
                notes = melodyNotesOf(notes, first.clip, music, grid),
                downbeat = grid.meter.beat * first.pickupBeats,
            )
        }.filterValues { phrase -> phrase.notes.any { it.interval != null } }
        phrases.takeIf { it.isNotEmpty() }?.let {
            MelodyTrack(
                trackId = TrackId.random(),
                musicId = music.musicId,
                name = name,
                notations = phrases.values.toList(),
                arrangements = emptyList(),
                sections = phrases.entries.associate { (section, phrase) -> section.sectionId to phrase.notationId },
                instrument = instrument,
            )
        }
    }
    val added = listOfNotNull(
        chordTrack,
        if (tracks.melody) lineTrackOf(analysis.melody, "Melody", MelodyInstrument.Vocal) else null,
        if (tracks.bass) lineTrackOf(analysis.bass, "Bass", MelodyInstrument.Bass) else null,
        if (tracks.drums) drumTrackOf(analysis, firsts.mapValues { it.value.clip }, music, grid) else null,
    )
    return MusicSheet(
        music = music.copy(
            sections = sections,
            arrangement = heard.map { sectionOf(it).sectionId },
            trackOrder = added.map { it.trackId },
        ),
        tracks = added,
    )
}

/**
 * A [clip] section on [grid], with the beats before its first downbeat, a pickup, and its [shape]: its group, its role
 * and the bars from that downbeat.
 */
private class HeardSection(val clip: ClipSection, grid: BeatGrid) {
    val pickupBeats = (clip.startBeat until clip.endBeat).firstOrNull { grid.isDownbeat(it) }
        ?.let { it - clip.startBeat } ?: 0
    val shape = SectionShape(
        group = clip.group,
        role = clip.role,
        measures = maxOf(1, (clip.endBeat - clip.startBeat - pickupBeats + grid.meter.beats - 1) / grid.meter.beats),
    )
}

/** What makes heard sections one section of the music: the same [group], so the same [role], and as many [measures]. */
private data class SectionShape(val group: Int, val role: SectionRole, val measures: Int)

/**
 * [chords] with each chord that arrives on the last beat of a bar and holds through the downbeat moved onto the
 * downbeat, the last beat keeping the chord before it.
 */
private fun onDownbeats(chords: List<HeardChord>, grid: BeatGrid) = chords.mapIndexed { beat, chord ->
    val isPushed = beat > 0 && beat + 1 < chords.size && grid.isDownbeat(beat + 1) &&
        chord != chords[beat - 1] && chord == chords[beat + 1]
    if (isPushed) chords[beat - 1] else chord
}

/** [chords], one a beat on [grid], as notes of [music]: each run of one chord held as one note, its root from the key. */
private fun notesOf(chords: List<HeardChord>, music: Music, grid: BeatGrid): List<ChordNote> {
    val notes = mutableListOf<ChordNote>()
    var runStart = 0
    for (beat in 1..chords.size) {
        if (beat < chords.size && chords[beat] == chords[runStart]) continue
        notes.add(ChordNote(chordOf(chords[runStart], music), grid.meter.beat * (beat - runStart)))
        runStart = beat
    }
    return notes
}

/**
 * The [notes] heard within [section] as notes of [music], each pitched from the key, with rests between them and to the
 * section's end, a note crossing either edge cut there.
 */
private fun melodyNotesOf(notes: List<HeardNote>, section: ClipSection, music: Music, grid: BeatGrid): List<MelodyNote> {
    val halfBeat = Beats(grid.meter.beat.ticks / 2)
    val from = section.startBeat * 2
    val to = section.endBeat * 2
    val out = mutableListOf<MelodyNote>()
    var cursor = from
    for (note in notes) {
        val start = maxOf(note.startHalfBeat, cursor)
        val end = minOf(note.startHalfBeat + note.halfBeats, to)
        if (end <= start) continue
        if (start > cursor) out.add(MelodyNote(null, halfBeat * (start - cursor)))
        out.add(MelodyNote(Interval.ofMidi(note.midi, music.key), halfBeat * (end - start)))
        cursor = end
    }
    if (to > cursor) out.add(MelodyNote(null, halfBeat * (to - cursor)))
    return out
}

/**
 * A drum track playing in each section of [firsts] the groove [analysis] heard in the first of its heard sections,
 * named Drums, or `null` when no grooves were heard.
 */
private fun drumTrackOf(
    analysis: ListenAnalysis,
    firsts: Map<Section, ClipSection>,
    music: Music,
    grid: BeatGrid,
): DrumTrack? {
    if (analysis.grooves.size != analysis.sections.size) return null
    val step = Beats(grid.meter.beat.ticks / 4)
    val grooves = firsts.mapValues { (_, clip) -> analysis.grooves[analysis.sections.indexOf(clip)] }
        .filterValues { it.kick.isNotEmpty() || it.snare.isNotEmpty() || it.hiHat.isNotEmpty() }
        .mapValues { (section, heard) ->
            val laneOf = { drum: Drum, steps: List<Int> ->
                val bar = (0 until heard.stepsPerBar).map { DrumBeat(if (it in steps) DrumHit.Normal else null, step) }
                DrumLane(drum, List(section.measures) { bar }.flatten())
            }
            val lanes = listOf(laneOf(Drum.Kick, heard.kick), laneOf(Drum.Snare, heard.snare), laneOf(Drum.HiHat, heard.hiHat))
            Groove(
                notationId = NotationId.random(),
                name = section.name,
                lanes = lanes,
                slotsPerMeasure = heard.stepsPerBar,
                measuresPerLine = MEASURES_PER_LINE,
            )
        }
    if (grooves.isEmpty()) return null
    return DrumTrack(
        trackId = TrackId.random(),
        musicId = music.musicId,
        name = "Drums",
        notations = grooves.values.toList(),
        arrangements = emptyList(),
        sections = grooves.entries.associate { (section, groove) -> section.sectionId to groove.notationId },
    )
}

/** [heard] as a chord of [music], its root counted from the tonic of the music's key. */
private fun chordOf(heard: HeardChord, music: Music) = Chord(
    root = Chroma.of(heard.root.value - music.key.tonic.value),
    quality = heard.quality,
    seventh = null,
    extension = null,
    alterations = emptySet(),
    additions = emptySet(),
    bass = null,
)

// as many bars to a line as the other notations hold
private const val MEASURES_PER_LINE = 4
