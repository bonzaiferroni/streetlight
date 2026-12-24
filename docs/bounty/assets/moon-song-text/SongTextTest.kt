package streetlight.model.music.text

import kampfire.model.Ok
import streetlight.model.music.Beats
import streetlight.model.music.Chroma
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MelodyNote
import streetlight.model.music.MelodyTrack
import streetlight.model.music.Meter
import streetlight.model.music.Mode
import streetlight.model.music.Music
import streetlight.model.music.MusicId
import streetlight.model.music.NotationId
import streetlight.model.music.Phrase
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.Song
import streetlight.model.music.SongId
import streetlight.model.music.Track
import streetlight.model.music.TrackId
import streetlight.model.music.notationsOf
import streetlight.model.music.withAddedNotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Writes a song as markdown and reads it back, as an export and an import do. */
class SongTextTest {

    @Test
    fun `a section that plays an unnamed notation and another keeps both`() = assertPartsKept(firstName = null)

    @Test
    fun `a section that plays a notation of its own name and another keeps both`() = assertPartsKept(firstName = "Verse")

    @Test
    fun `a section that plays two named notations keeps both`() = assertPartsKept(firstName = "Riff")

    @Test
    fun `an artist with a colon in their name is kept`() {
        val song = Song(SongId.random(), "Life Is Beautiful", "Sixx:A.M.")
        assertEquals("Sixx:A.M.", readBack(song, musicOf("Verse"), emptyList()).song.artist)
    }

    @Test
    fun `a section with a colon in its name is kept`() {
        val read = readBack(SONG, musicOf("Verse: quiet"), emptyList())
        assertEquals(listOf("Verse: quiet"), read.sheet.music.sections.map { it.name })
    }

    private fun assertPartsKept(firstName: String?) {
        val music = musicOf("Verse")
        val verse = music.sections.single()
        val first = phraseOf(firstName, midi = 60)
        val second = phraseOf("Part 2", midi = 64)
        val track = MelodyTrack(
            trackId = TrackId.random(),
            musicId = music.musicId,
            name = "Melody",
            notations = listOf(first, second),
            arrangements = emptyList(),
            sections = mapOf(verse.sectionId to first.notationId),
        ).withAddedNotation(verse, second.notationId)

        val sheet = readBack(SONG, music, listOf(track)).sheet
        val read = sheet.tracks.single()
        val played = read.sections[sheet.music.sections.single().sectionId]?.let { read.notationsOf(it) }.orEmpty()
        assertEquals(listOf(first.notes, second.notes), played.map { (it as Phrase).notes })
    }

    private fun readBack(song: Song, music: Music, tracks: List<Track>): SongMarkdownRead {
        val text = SongMarkdown.write(song, music, tracks)
        val blank = Music(MusicId.random(), song.songId, "", music.key, music.meter)
        return assertIs<Ok<SongMarkdownRead>>(SongMarkdown.read(text, Song(song.songId, "", ""), blank)).data
    }

    private fun musicOf(sectionName: String): Music {
        val section = Section(SectionId.random(), sectionName, 4)
        return Music(
            musicId = MusicId.random(),
            songId = SONG.songId,
            name = SONG.title,
            key = Key(Chroma.of(0), Mode.Major),
            meter = Meter(4, 4),
            sections = listOf(section),
            arrangement = listOf(section.sectionId),
        )
    }

    private fun phraseOf(name: String?, midi: Int) =
        Phrase(NotationId.random(), name, listOf(MelodyNote(Interval(midi - 60), Beats.of(8))))
}

private val SONG = Song(SongId.random(), "Wagon Wheel", "Old Crow Medicine Show")
