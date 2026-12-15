package streetlight.model.music.analysis

import streetlight.model.music.ChordQuality
import streetlight.model.music.ChordTrack
import streetlight.model.music.Chroma
import streetlight.model.music.Drum
import streetlight.model.music.DrumTrack
import streetlight.model.music.Key
import streetlight.model.music.MelodyTrack
import streetlight.model.music.MelodyInstrument
import streetlight.model.music.Mode
import streetlight.model.music.Music
import streetlight.model.music.MusicId
import streetlight.model.music.MusicSheet
import streetlight.model.music.SongId
import streetlight.model.music.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals

class HeardMusicTest {

    @Test
    fun `a verse, a chorus and the verse again become two sections of the music played in that order`() {
        val heard = heardSheetOf(G_MUSIC, ANALYSIS, TRACKS)!!

        assertEquals(listOf("Verse" to 2, "Chorus" to 2), heard.music.sections.map { it.name to it.measures })
        val (verse, chorus) = heard.music.sections.map { it.sectionId }
        assertEquals(listOf(verse, chorus, verse), heard.music.arrangement)
    }

    @Test
    fun `chords are held as notes rooted from the key with a pushed chord moved onto its downbeat`() {
        val heard = heardSheetOf(G_MUSIC, ANALYSIS, TRACKS)!!
        val track = heard.chordTrack
        val progressionOf = { name: String ->
            val section = heard.music.sections.first { it.name == name }
            track.notations.first { it.notationId == track.sections[section.sectionId] }
        }
        val beat = G_MUSIC.time.beat

        // the pickup D, then G through the C pushed onto the last beat before the chorus
        val verse = progressionOf("Verse")
        assertEquals(listOf(7 to beat * 1, 0 to beat * 8), verse.notes.map { it.chord!!.root.value to it.beats })
        assertEquals(beat * 1, verse.downbeat)
        val chorus = progressionOf("Chorus")
        assertEquals(listOf(5 to beat * 4, 7 to beat * 4), chorus.notes.map { it.chord!!.root.value to it.beats })
    }

    @Test
    fun `a sung note is placed in its section with rests around it and pitched from the key`() {
        val heard = heardSheetOf(G_MUSIC, ANALYSIS, TRACKS)!!
        val track = heard.melodyTrack
        val section = heard.music.sections.first { it.name == "Verse" }
        val phrase = track.notations.first { it.notationId == track.sections[section.sectionId] }
        val beat = G_MUSIC.time.beat

        // a rest of a beat, the G above middle C, the tonic, for two beats, then rests to the section's end
        assertEquals(listOf(null to beat * 1, 0 to beat * 2, null to beat * 6), phrase.notes.map { it.interval?.semitones to it.beats })
    }

    @Test
    fun `a bass line becomes a melody track of the bass type`() {
        val heard = heardSheetOf(G_MUSIC, ANALYSIS, TRACKS)!!

        assertEquals(MelodyInstrument.Vocal, heard.melodyTrack.instrument)
        assertEquals(MelodyInstrument.Bass, heard.bassTrack.instrument)
        assertEquals("Bass", heard.bassTrack.name)
    }

    @Test
    fun `a groove heard in a section plays through each of its bars`() {
        val heard = heardSheetOf(G_MUSIC, ANALYSIS.copy(grooves = List(3) { BACKBEAT }), TRACKS)!!
        val track = heard.drumTrack
        val section = heard.music.sections.first { it.name == "Verse" }
        val groove = track.notations.first { it.notationId == track.sections[section.sectionId] }

        assertEquals(G_MUSIC.time.measure * 2, groove.length)
        val snare = groove.lanes.first { it.drum == Drum.Snare }
        assertEquals(listOf(4, 12, 20, 28), snare.beats.indices.filter { snare.beats[it].hit != null })
    }

    @Test
    fun `a section where no drum was heard is left out of the drum track, and silence makes none`() {
        val silent = HeardGroove(16, emptyList(), emptyList(), emptyList())
        val heard = heardSheetOf(G_MUSIC, ANALYSIS.copy(grooves = listOf(BACKBEAT, silent, BACKBEAT)), TRACKS)!!
        val chorus = heard.music.sections.first { it.name == "Chorus" }

        assertEquals(null, heard.drumTrack.sections[chorus.sectionId])
        assertEquals(null, heardSheetOf(G_MUSIC, ANALYSIS.copy(grooves = List(3) { silent }), TRACKS)!!.drumTrackOrNull)
    }

    @Test
    fun `an analysis without chords still gives its sections and melody, and no chord track`() {
        val heard = heardSheetOf(G_MUSIC, ANALYSIS.copy(chords = emptyList()), TRACKS)!!

        assertEquals(listOf("Verse", "Chorus"), heard.music.sections.map { it.name })
        assertEquals(null, heard.tracks.filterIsInstance<ChordTrack>().firstOrNull())
        assertEquals(MelodyInstrument.Vocal, heard.melodyTrack.instrument)
    }
}

// kick on 1 and 3, snare on 2 and 4, eighths on the hi-hat
private val BACKBEAT = HeardGroove(16, kick = listOf(0, 8), snare = listOf(4, 12), hiHat = (0 until 16 step 2).toList())

private val TRACKS = ExpectedTracks()

private fun chord(root: Int) = HeardChord(Chroma.of(root), ChordQuality.Major)

private val G_MUSIC = Music(MusicId.random(), SongId.random(), "Test", Key(Chroma.of(7), Mode.Major), TimeSignature(4, 4))

private val MusicSheet.chordTrack get() = tracks.filterIsInstance<ChordTrack>().single()
private val MusicSheet.melodyTrack get() = tracks.filterIsInstance<MelodyTrack>().single { it.instrument == MelodyInstrument.Vocal }
private val MusicSheet.bassTrack get() = tracks.filterIsInstance<MelodyTrack>().single { it.instrument == MelodyInstrument.Bass }
private val MusicSheet.drumTrack get() = tracks.filterIsInstance<DrumTrack>().single()
private val MusicSheet.drumTrackOrNull get() = tracks.filterIsInstance<DrumTrack>().singleOrNull()

// a pickup beat of D, then the verse: G for two bars with C pushed onto the last beat; the chorus: C, D; the verse again
private val CHORDS = listOf(2) + List(7) { 7 } + listOf(0) + List(4) { 0 } + List(4) { 2 } + List(8) { 7 }

private val ANALYSIS = ListenAnalysis(
    keyGuesses = emptyList(),
    tempoGuesses = emptyList(),
    beatGrid = BeatGrid(List(CHORDS.size) { it * 0.5 }, TimeSignature(4, 4), downbeatPhase = 1),
    sections = listOf(
        ClipSection(0, 9, 0, SectionRole.Verse, 1),
        ClipSection(9, 17, 1, SectionRole.Chorus),
        ClipSection(17, 25, 0, SectionRole.Verse, 2),
    ),
    chords = CHORDS.map(::chord),
    melody = listOf(HeardNote(startHalfBeat = 2, halfBeats = 4, midi = 67)),
    bass = listOf(HeardNote(startHalfBeat = 2, halfBeats = 16, midi = 43)),
)
