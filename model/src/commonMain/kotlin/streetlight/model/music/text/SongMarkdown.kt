package streetlight.model.music.text

import kampfire.model.Ok
import kampfire.model.Outcome
import kampfire.model.Problem
import streetlight.model.music.ChordTrack
import streetlight.model.music.DrumTrack
import streetlight.model.music.LyricTrack
import streetlight.model.music.MelodyTrack
import streetlight.model.music.Music
import streetlight.model.music.MusicSheet
import streetlight.model.music.PolyTrack
import streetlight.model.music.Song
import streetlight.model.music.Track
import streetlight.model.music.TrackId
import streetlight.model.music.TrackType
import streetlight.model.music.freeTrackNameOf
import streetlight.model.music.orderTracks

/**
 * The reader and writer of a whole song as markdown: its title as a heading with its artist on the next line, the text
 * of its music, then a heading per track naming it and its type, as `## Harmony (Melody)`, over its text.
 */
object SongMarkdown {
    /**
     * Reads [text] onto [song] and [music], or gives the problem of a track heading that names no known type.
     *
     * The notation of the music and each track is read as far as it can be, and the result says whether all of it
     * was. The music is named for the song's title. Each track is given a new id, and one named as an earlier one takes
     * the name with the first free number after it, as `Melody 2`. A melody names its lyric track by that name.
     */
    fun read(text: String, song: Song, music: Music): Outcome<SongMarkdownRead> {
        val lines = text.lines()
        val titleIndex = lines.indexOfFirst { it.startsWith(TITLE_PREFIX) }
        val trackIndexes = lines.indices.filter { lines[it].startsWith(TRACK_PREFIX) }

        // read title, artist and music
        val musicStart = titleIndex + 1
        val musicEnd = trackIndexes.firstOrNull() ?: lines.size
        val artist = lines.getOrNull(musicStart)?.takeIf { titleIndex >= 0 && it.isNotBlank() && ':' !in it }?.trim()
        val musicFrom = if (artist != null) musicStart + 1 else musicStart
        val musicParse = MusicParser.read(lines.subList(musicFrom, musicEnd).joinToString("\n"), music)
        val readMusic = musicParse.value
        val readSong = song.copy(
            title = lines.getOrNull(titleIndex)?.removePrefix(TITLE_PREFIX)?.trim() ?: song.title,
            artist = artist ?: song.artist,
        )

        // name each track and its type
        val trackNames = mutableSetOf<String>()
        val headings = trackIndexes.mapIndexed { index, headingIndex ->
            val heading = lines[headingIndex]
            val match = TRACK_HEADING.matchEntire(heading.trim())
            val type = match?.let { TrackType.entries.firstOrNull { it.name.equals(match.groupValues[2], ignoreCase = true) } }
                ?: return SongMarkdownProblem.trackHeadingOf(headingIndex + 1, heading)
            val trackName = freeTrackNameOf(match.groupValues[1].trim(), trackNames).also { trackNames.add(it) }
            val end = trackIndexes.getOrNull(index + 1) ?: lines.size
            TrackHeading(TrackId.random(), trackName, type, lines.subList(headingIndex + 1, end).joinToString("\n"))
        }

        // read each track
        val names = SectionNames(readMusic.sections)
        val lyricTrackIds = headings.filter { it.type == TrackType.Lyrics }.associate { it.name to it.trackId }
        val trackParses = headings.map { (trackId, trackName, type, trackText) ->
            when (type) {
                TrackType.Chords -> ChordParser(readMusic.key).read(trackId, readMusic.musicId, trackName, trackText, readMusic.meter, names)
                TrackType.Melody -> MelodyParser(readMusic.key)
                    .read(trackId, readMusic.musicId, trackName, trackText, readMusic.meter, names, lyricTrackIds)
                TrackType.Lyrics -> LyricParser.read(trackId, readMusic.musicId, trackName, trackText, readMusic.meter, names)
                TrackType.Drums -> DrumParser.read(trackId, readMusic.musicId, trackName, trackText, readMusic.meter, names)
                TrackType.Poly -> PolyParser(readMusic.key).read(trackId, readMusic.musicId, trackName, trackText, readMusic.meter, names)
            }
        }
        val tracks = trackParses.map { it.value }

        val sheet = MusicSheet(readMusic.copy(name = readSong.title, trackOrder = tracks.map { it.trackId }), tracks)
        val isComplete = musicParse.errors.isEmpty() && trackParses.all { it.errors.isEmpty() }
        return Ok(SongMarkdownRead(readSong, sheet, isComplete))
    }

    /** Writes [song] with its [music] and [tracks]. */
    fun write(song: Song, music: Music, tracks: List<Track>): String {
        val heading = listOfNotNull("$TITLE_PREFIX${song.title}", song.artist.takeIf { it.isNotBlank() }).joinToString("\n")
        val trackNames = tracks.associate { it.trackId to it.name }
        val orderedTracks = tracks.orderTracks(music.trackOrder)
        val blocks = listOf(heading, MusicParser.write(music)) + orderedTracks.flatMap { track ->
            listOf("$TRACK_PREFIX${track.name} (${track.trackType.name})", writeTrack(track, music, trackNames))
        }
        return blocks.joinToString("\n\n", postfix = "\n")
    }

    private fun writeTrack(track: Track, music: Music, trackNames: Map<TrackId, String>): String {
        val names = SectionNames(music.sections)
        return when (track) {
            is ChordTrack -> ChordParser(music.key).write(track, music.meter, names)
            is MelodyTrack -> MelodyParser(music.key).write(track, music.meter, names, trackNames)
            is LyricTrack -> LyricParser.write(track, music.meter, names)
            is DrumTrack -> DrumParser.write(track, music.meter, names)
            is PolyTrack -> PolyParser(music.key).write(track, music.meter, names)
        }
    }
}

/** The heading of a track in a song's markdown, naming the track [trackId] [name] and its [type], over its [text]. */
private data class TrackHeading(
    val trackId: TrackId,
    val name: String,
    val type: TrackType,
    val text: String,
)

/** A song read from markdown: its [song], the [sheet] of its music, and whether all of its text could be read. */
data class SongMarkdownRead(
    val song: Song,
    val sheet: MusicSheet,
    val isComplete: Boolean,
)

/** Problems of reading a song from markdown. */
object SongMarkdownProblem {
    /** The problem of the track [heading] on [line], which names no known type. */
    fun trackHeadingOf(line: Int, heading: String) = Problem("Line $line: $heading needs a track type, as ## Melody (Melody)")
}

private const val TITLE_PREFIX = "# "
private const val TRACK_PREFIX = "## "
private val TRACK_HEADING = Regex("""## (.+)\((\w+)\)""")
