package streetlight.model.music.ui

import streetlight.model.music.Beats
import streetlight.model.music.Chroma
import streetlight.model.music.Key
import streetlight.model.music.Meter
import streetlight.model.music.Mix
import streetlight.model.music.MixId
import streetlight.model.music.MixNotation
import streetlight.model.music.Mode
import streetlight.model.music.Music
import streetlight.model.music.MusicId
import streetlight.model.music.MusicSheet
import streetlight.model.music.NotationId
import streetlight.model.music.Passage
import streetlight.model.music.PolyTrack
import streetlight.model.music.Section
import streetlight.model.music.SectionId
import streetlight.model.music.SongId
import streetlight.model.music.TrackId
import kotlin.test.Test
import kotlin.test.assertEquals

class MixTimelineTest {

    private val verse = Section(SectionId.random(), "Verse", 2)
    private val chorus = Section(SectionId.random(), "Chorus", 4)

    @Test
    fun `the first capture starts after the lead-in with its pickup inside the lead-in`() {
        val riff = passageOf(measures = 2, pickupBeats = 1)
        val timeline = timelineOf(listOf(trackOf(verse to riff)), listOf(MixNotation(riff.notationId)))

        val capture = timeline.captures.single()
        assertEquals(measures(3), capture.startTick)
        assertEquals(measures(3) - beats(1), capture.windowTick)
    }

    @Test
    fun `a capture with a pickup starts on the first downbeat that leaves room for it`() {
        val first = passageOf(measures = 2)
        val second = passageOf(measures = 2, pickupBeats = 1)
        val tracks = listOf(trackOf(verse to first), trackOf(verse to second))
        val timeline = timelineOf(tracks, listOf(MixNotation(first.notationId), MixNotation(second.notationId)))

        // the first ends at measure 5, so the second's pickup fills the end of it and it starts at measure 6
        assertEquals(listOf(measures(3), measures(6)), timeline.captures.map { it.startTick })
    }

    @Test
    fun `a capture of a part measure is followed by one on the next downbeat`() {
        val first = passageOf(measures = 1, extraBeats = 2)
        val second = passageOf(measures = 2)
        val tracks = listOf(trackOf(verse to first), trackOf(verse to second))
        val timeline = timelineOf(tracks, listOf(MixNotation(first.notationId), MixNotation(second.notationId)))

        assertEquals(listOf(measures(3), measures(5)), timeline.captures.map { it.startTick })
    }

    @Test
    fun `a capture plays again each time its track plays the notation`() {
        val riff = passageOf(measures = 2)
        val fill = passageOf(measures = 4)
        val track = trackOf(verse to riff, chorus to fill)
        val timeline = timelineOf(listOf(track), listOf(MixNotation(riff.notationId)), listOf(verse, chorus, verse))

        assertEquals(measures(5), timeline.performanceTick)
        assertEquals(listOf(measures(5), measures(11)), timeline.captures.single().playTicks)
        assertEquals(measures(13), timeline.endTick)
    }

    @Test
    fun `a notation the song no longer holds is left out`() {
        val riff = passageOf(measures = 2)
        val items = listOf(MixNotation(NotationId.random()), MixNotation(riff.notationId))
        val timeline = timelineOf(listOf(trackOf(verse to riff)), items)

        assertEquals(listOf(riff.notationId), timeline.captures.map { it.notationId })
        assertEquals(measures(3), timeline.captures.single().startTick)
    }

    @Test
    fun `a mix of no captures performs right after the lead-in`() {
        val timeline = timelineOf(listOf(trackOf(verse to passageOf(measures = 2))), emptyList())

        assertEquals(timeline.leadTicks, timeline.performanceTick)
        assertEquals(timeline.endTick, timeline.clickEndTick)
    }

    @Test
    fun `a capture that keeps time loops whole under the captures after it, and the click stops`() {
        val groove = passageOf(measures = 2)
        val solo = passageOf(measures = 5)
        val tracks = listOf(trackOf(verse to groove), trackOf(verse to solo))
        val timeline = timelineOf(tracks, listOf(MixNotation(groove.notationId, keepsTime = true), MixNotation(solo.notationId)))

        // five measures hold two whole loops of two, and the fifth has no room for another
        assertEquals(measures(10), timeline.performanceTick)
        assertEquals(listOf(measures(5), measures(7), measures(10)), timeline.captures.first().playTicks)
        assertEquals(measures(5), timeline.clickEndTick)
    }

    @Test
    fun `the last loop of a capture that keeps time ends before the pickup of the performance`() {
        val groove = passageOf(measures = 1)
        val solo = passageOf(measures = 2)
        val tune = passageOf(measures = 2, pickupBeats = 1)
        val tracks = listOf(trackOf(verse to groove), trackOf(verse to solo), trackOf(verse to tune))
        val timeline = timelineOf(tracks, listOf(MixNotation(groove.notationId, keepsTime = true), MixNotation(solo.notationId)))

        assertEquals(measures(7), timeline.performanceTick)
        assertEquals(listOf(measures(4), measures(5), measures(7)), timeline.captures.first().playTicks)
    }

    private fun timelineOf(tracks: List<PolyTrack>, items: List<MixNotation>, arrangement: List<Section> = listOf(verse)): MixTimeline {
        val music = Music(
            musicId = MUSIC_ID,
            songId = SongId.random(),
            name = "Song",
            key = Key(Chroma.of(0), Mode.Major),
            meter = FOUR_FOUR,
            sections = listOf(verse, chorus),
            arrangement = arrangement.map { it.sectionId },
        )
        val source = MusicSheet(music, tracks).musicSourceOf(MusicTarget())
        return source.mixTimelineOf(Mix(MixId.random(), MUSIC_ID, "Mix", items), leadMeasures = 3)
    }

    private fun trackOf(vararg plays: Pair<Section, Passage>) = PolyTrack(
        trackId = TrackId.random(),
        musicId = MUSIC_ID,
        name = "Track",
        notations = plays.map { it.second }.distinct(),
        arrangements = emptyList(),
        sections = plays.associate { (section, passage) -> section.sectionId to passage.notationId },
    )

    private fun passageOf(measures: Int, extraBeats: Int = 0, pickupBeats: Int = 0) = Passage(
        notationId = NotationId.random(),
        name = null,
        notes = emptyList(),
        length = Beats(measures(measures) + beats(extraBeats)),
        downbeat = Beats.of(pickupBeats),
    )

    private fun beats(count: Int) = Beats.of(count).ticks
    private fun measures(count: Int) = FOUR_FOUR.measure.ticks * count
}

private val MUSIC_ID = MusicId.random()
private val FOUR_FOUR = Meter(4, 4)
