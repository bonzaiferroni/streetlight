package streetlight.model.music.analysis

import streetlight.model.music.Chord
import streetlight.model.music.ChordNote
import streetlight.model.music.ChordTrack
import streetlight.model.music.Chroma
import streetlight.model.music.Music
import streetlight.model.music.NotationId
import streetlight.model.music.Progression
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.TrackId

/** What a reference clip's analysis makes of a music: the [music] with the sections heard, and its [chordTrack]. */
class HeardMusic(val music: Music, val chordTrack: ChordTrack)

/**
 * [music] with the sections [analysis] heard in place of its sections and arrangement, and a chord track named
 * [trackName] playing the chords heard in each, or `null` before the analysis hears sections and chords. Repeats of a
 * letter that last as many bars share a section, named `Section A` and so on; a repeat of another length is a section
 * of its own, as `Section B 2`. A chord pushed onto the last beat of a bar is written on the downbeat it carries into.
 */
fun heardMusicOf(music: Music, analysis: ListenAnalysis, trackName: String): HeardMusic? {
    val grid = analysis.beatGrid ?: return null
    if (analysis.sections.isEmpty() || analysis.chords.size < grid.beatSeconds.size) return null
    val chords = onDownbeats(analysis.chords, grid)
    val heard = analysis.sections.map { HeardSection(it, grid) }
    val shapes = heard.map { it.shape }.distinct()
    val sections = shapes.map { shape ->
        val number = shapes.filter { it.letter == shape.letter }.indexOf(shape) + 1
        val name = if (number == 1) "Section ${shape.letter}" else "Section ${shape.letter} $number"
        Section(SectionId.random(), name, shape.measures)
    }
    val sectionOf = { section: HeardSection -> sections[shapes.indexOf(section.shape)] }
    val progressions = sections.associateWith { section ->
        val first = heard.first { sectionOf(it) == section }
        Progression(
            notationId = NotationId.random(),
            name = section.name,
            notes = notesOf(chords.subList(first.clip.startBeat, first.clip.endBeat), music, grid),
            downbeat = grid.time.beat * first.pickupBeats,
        )
    }
    val track = ChordTrack(
        trackId = TrackId.random(),
        musicId = music.musicId,
        name = trackName,
        notations = progressions.values.toList(),
        arrangements = emptyList(),
        sections = progressions.entries.associate { (section, progression) -> section.sectionId to progression.notationId },
    )
    val heardMusic = music.copy(sections = sections, arrangement = heard.map { sectionOf(it).sectionId })
    return HeardMusic(heardMusic, track)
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
