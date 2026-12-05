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
import streetlight.model.music.MelodyType
import streetlight.model.music.Music
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import streetlight.model.music.Progression
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.TrackId

/**
 * What a reference clip's analysis makes of a music: the [music] with the sections heard, and its [chordTrack],
 * [melodyTrack], [bassTrack] and [drumTrack], each `null` when nothing of it was heard.
 */
class HeardMusic(
    val music: Music,
    val chordTrack: ChordTrack?,
    val melodyTrack: MelodyTrack?,
    val bassTrack: MelodyTrack?,
    val drumTrack: DrumTrack?,
)

/** The names of the tracks a [HeardMusic] adds: its [chords], [melody], [bass] and [drums]. */
class HeardTrackNames(val chords: String, val melody: String, val bass: String, val drums: String)

/**
 * [music] with the sections [analysis] heard in place of its sections and arrangement, and tracks named by [names]
 * playing the chords, the melody, the bass line and the drums heard in each, or `null` before the analysis hears
 * sections. A section's drums are its groove, played through each of its bars. A section where a track
 * heard nothing is left out of it, and a track that heard nothing anywhere is not made. Repeats of a
 * letter that last as many bars share a section, named `Section A` and so on; a repeat of another length is a section
 * of its own, as `Section B 2`. A chord pushed onto the last beat of a bar is written on the downbeat it carries into.
 */
fun heardMusicOf(music: Music, analysis: ListenAnalysis, names: HeardTrackNames): HeardMusic? {
    val grid = analysis.beatGrid ?: return null
    if (analysis.sections.isEmpty()) return null
    val heard = analysis.sections.map { HeardSection(it, grid) }
    val shapes = heard.map { it.shape }.distinct()
    val sections = shapes.map { shape ->
        val number = shapes.filter { it.letter == shape.letter }.indexOf(shape) + 1
        val name = if (number == 1) "Section ${shape.letter}" else "Section ${shape.letter} $number"
        Section(SectionId.random(), name, shape.measures)
    }
    val sectionOf = { section: HeardSection -> sections[shapes.indexOf(section.shape)] }
    val firsts = sections.associateWith { section -> heard.first { sectionOf(it) == section } }
    val chordTrack = if (analysis.chords.size < grid.beatSeconds.size) null else {
        val chords = onDownbeats(analysis.chords, grid)
        val progressions = sections.associateWith { section ->
            val first = firsts.getValue(section)
            Progression(
                notationId = NotationId.random(),
                name = section.name,
                notes = notesOf(chords.subList(first.clip.startBeat, first.clip.endBeat), music, grid),
                downbeat = grid.time.beat * first.pickupBeats,
            )
        }
        ChordTrack(
            trackId = TrackId.random(),
            musicId = music.musicId,
            name = names.chords,
            notations = progressions.values.toList(),
            arrangements = emptyList(),
            sections = progressions.entries.associate { (section, progression) -> section.sectionId to progression.notationId },
        )
    }
    val lineTrackOf = { notes: List<HeardNote>, name: String, melodyType: MelodyType ->
        val phrases = sections.associateWith { section ->
            val first = firsts.getValue(section)
            Phrase(
                notationId = NotationId.random(),
                name = section.name,
                notes = melodyNotesOf(notes, first.clip, music, grid),
                downbeat = grid.time.beat * first.pickupBeats,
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
                melodyType = melodyType,
            )
        }
    }
    val heardMusic = music.copy(sections = sections, arrangement = heard.map { sectionOf(it).sectionId })
    return HeardMusic(
        music = heardMusic,
        chordTrack = chordTrack,
        melodyTrack = lineTrackOf(analysis.melody, names.melody, MelodyType.Vocal),
        bassTrack = lineTrackOf(analysis.bass, names.bass, MelodyType.Bass),
        drumTrack = drumTrackOf(analysis, firsts.mapValues { it.value.clip }, music, grid, names.drums),
    )
}

/**
 * A [clip] section on [grid], with the beats before its first downbeat, a pickup, and its [shape]: its letter and the
 * bars from that downbeat.
 */
private class HeardSection(val clip: ClipSection, grid: BeatGrid) {
    val pickupBeats = (clip.startBeat until clip.endBeat).firstOrNull { grid.isDownbeat(it) }
        ?.let { it - clip.startBeat } ?: 0
    val shape = SectionShape(
        letter = clip.letter,
        measures = maxOf(1, (clip.endBeat - clip.startBeat - pickupBeats + grid.time.beats - 1) / grid.time.beats),
    )
}

/** What makes heard sections one section of the music: the same [letter] and as many [measures]. */
private data class SectionShape(val letter: String, val measures: Int)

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
        notes.add(ChordNote(chordOf(chords[runStart], music), grid.time.beat * (beat - runStart)))
        runStart = beat
    }
    return notes
}

/**
 * The [notes] heard within [section] as notes of [music], each pitched from the key, with rests between them and to the
 * section's end, a note crossing either edge cut there.
 */
private fun melodyNotesOf(notes: List<HeardNote>, section: ClipSection, music: Music, grid: BeatGrid): List<MelodyNote> {
    val halfBeat = Beats(grid.time.beat.ticks / 2)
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
 * named [name], or `null` when no grooves were heard.
 */
private fun drumTrackOf(
    analysis: ListenAnalysis,
    firsts: Map<Section, ClipSection>,
    music: Music,
    grid: BeatGrid,
    name: String,
): DrumTrack? {
    if (analysis.grooves.size != analysis.sections.size) return null
    val step = Beats(grid.time.beat.ticks / 4)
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
        name = name,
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
