package streetlight.model.music.text

import streetlight.model.music.Articulation
import streetlight.model.music.Beats
import streetlight.model.music.pickupCountOf
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MelodyInstrument
import streetlight.model.music.MelodyNote
import streetlight.model.music.MelodyTrack
import streetlight.model.music.Phrase
import streetlight.model.music.NotationId
import streetlight.model.music.TimeSignature
import streetlight.model.music.MusicId
import streetlight.model.music.TrackId

/**
 * The parser of a melody track's jianpu, with degrees counted from the [Key.majorTonic] of [key].
 *
 * A note is a degree `1`–`7`, or `0` for a rest, a quarter note long in every meter. An accidental before the degree
 * raises or lowers it, and `'` or `,` after it moves it an octave up or down. Then `\` halves it, `\\` quarters it, and
 * `.` adds half its length, as `#4,\.`. `-` holds the note before for a quarter note, and `~` ties the next note to it.
 * `(` after a note opens a slur and `)` after a later one closes it, as `1 ( 2 3 )`, each note of it but the last played
 * [Articulation.Legato] into the next; a slur may cross bar lines but not the end of its phrase.
 * The notes before the first bar line of a phrase are its pickup. A token that cannot be read is reported and skipped.
 *
 * The track's `-lyrics:` property names the lyric track sung to it, as `-lyrics: Lyrics`, and `-instrument:` its
 * [MelodyInstrument], a voice when left out.
 */
class MelodyParser(
    private val key: Key,
) {
    /**
     * Reads the melody track [trackId] of the music [musicId], named [name], from [text], with measures checked against
     * [time], the music's sections found in [names] and its lyric tracks by name in [lyricTrackIds].
     */
    fun read(
        trackId: TrackId,
        musicId: MusicId,
        name: String,
        text: String,
        time: TimeSignature,
        names: SectionNames,
        lyricTrackIds: Map<String, TrackId> = emptyMap(),
    ): NotationParse<MelodyTrack> {
        val errors = mutableListOf<NotationError>()
        val trackText = readTrackText(text, errors, names, setOf(LYRICS, INSTRUMENT))
        val phrases = trackText.notations.map { readNotation(it, time, errors) }
        val lyrics = trackText.propertyOf(LYRICS)?.let { property ->
            lyricTrackIds[property.value]
                ?: null.also { errors.add(NotationError(property.line, "No lyric track named ${property.value}")) }
        }
        val instrument = trackText.instrumentOf(MelodyInstrument.entries, errors) ?: MelodyInstrument.Vocal
        val track = MelodyTrack(
            trackId, musicId, name, phrases, trackText.arrangements, trackText.sections, trackText.capo, lyrics, instrument,
        )
        return NotationParse(track, errors)
    }

    /** Reads the notation [notationId] named [name] from [text], the lines of its measures alone, checked against [time]. */
    fun readNotation(notationId: NotationId, name: String?, text: String, time: TimeSignature): NotationParse<Phrase> {
        val errors = mutableListOf<NotationError>()
        return NotationParse(readNotation(notationTextOf(notationId, name, text, errors), time, errors), errors)
    }

    private fun readNotation(notation: NotationText, time: TimeSignature, errors: MutableList<NotationError>): Phrase {
        val notes = mutableListOf<MelodyNote>()
        var downbeat = Beats(0)
        var isTied = false
        var isSlurred = false
        val segments = notation.toSegments()
        segments.pickup?.let { segment ->
            fun error(message: String) = errors.add(NotationError(segment.line, message))
            val read = readSegment(segment.text, QUARTER, notes, isTied, isSlurred, ::error)
            isTied = read.isTied
            isSlurred = read.isSlurred
            downbeat = Beats(read.ticks)
            pickupProblemOf(read.ticks, time)?.let(::error)
        }
        segments.measures.forEachIndexed { index, segment ->
            fun error(message: String) = errors.add(NotationError(segment.line, message))
            val read = readSegment(segment.text, QUARTER, notes, isTied, isSlurred, ::error)
            isTied = read.isTied
            isSlurred = read.isSlurred
            measureProblemOf(read.ticks, index == segments.measures.lastIndex, time)?.let(::error)
        }
        if (isSlurred) errors.add(NotationError((segments.measures.lastOrNull() ?: segments.pickup)?.line ?: 0, "A slur left open"))
        return Phrase(
            notation.notationId, notation.name, notes, downbeat,
            measuresPerLineOf(notation.lines, MEASURES_PER_LINE), notation.dynamic,
        )
    }

    /** The ticks a segment of jianpu filled, and whether it ends on a tie to the next note or within a slur. */
    private data class SegmentRead(val ticks: Int, val isTied: Boolean, val isSlurred: Boolean)

    /**
     * Reads the tokens of [text] onto the end of [notes], tying its first note to the last when [isTied] and slurring it
     * to the last when [isSlurred].
     */
    private fun readSegment(
        text: String,
        beat: Beats,
        notes: MutableList<MelodyNote>,
        isTied: Boolean,
        isSlurred: Boolean,
        error: (String) -> Unit,
    ): SegmentRead {
        var isTied = isTied
        var isSlurred = isSlurred
        var ticks = 0
        for (token in tokensOf(text)) {
            when (token) {
                HOLD -> {
                    val last = notes.lastOrNull()
                    if (last?.interval == null) error("A hold with no note before it")
                    else {
                        notes[notes.lastIndex] = last.copy(beats = last.beats + beat)
                        ticks += beat.ticks
                    }
                }
                TIE -> if (notes.lastOrNull()?.interval == null) error("A tie with no note before it") else isTied = true
                // each note of a slur is held into the next, and its last note into none
                SLUR_OPEN -> when {
                    notes.isEmpty() -> error("A slur with no note before it")
                    isSlurred -> error("A slur opened within a slur")
                    else -> {
                        notes[notes.lastIndex] = notes.last().copy(articulation = Articulation.Legato)
                        isSlurred = true
                    }
                }
                SLUR_CLOSE -> if (!isSlurred) error("A slur closed with none open") else {
                    notes[notes.lastIndex] = notes.last().copy(articulation = null)
                    isSlurred = false
                }
                else -> {
                    val note = readNote(token, beat)?.let { if (isSlurred) it.copy(articulation = Articulation.Legato) else it }
                    if (note == null) {
                        error("Unknown note $token")
                        continue
                    }
                    ticks += note.beats.ticks
                    val last = notes.lastOrNull()
                    when {
                        !isTied -> notes.add(note)
                        last != null && last.interval == note.interval ->
                            notes[notes.lastIndex] = last.copy(beats = last.beats + note.beats)
                        else -> {
                            error("A tie between different pitches")
                            notes.add(note)
                        }
                    }
                    isTied = false
                }
            }
        }
        return SegmentRead(ticks, isTied, isSlurred)
    }

    private fun readNote(token: String, beat: Beats): MelodyNote? {
        val match = NOTE.matchEntire(token) ?: return null
        val (accidental, degreeText, octaves, length, dot) = match.destructured
        val beats = lengthOf(length, dot, beat)
        val degree = degreeText.toInt()
        if (degree == 0) return if (accidental.isEmpty() && octaves.isEmpty()) MelodyNote(null, beats) else null
        val octave = octaves.count { it == OCTAVE_UP } - octaves.count { it == OCTAVE_DOWN }
        val semitones = degreePitchOf(degree, accidental.firstOrNull()?.toAccidental() ?: 0, key)
        return MelodyNote(Interval.ofMidi(MIDDLE_C + semitones + octave * 12, key), beats)
    }

    /**
     * Writes [track] as the jianpu [read] reads, with measures cut by [time], sections named by [names] and its lyric
     * track named by [trackNames].
     */
    fun write(track: MelodyTrack, time: TimeSignature, names: SectionNames, trackNames: Map<TrackId, String> = emptyMap()): String {
        val properties = buildMap {
            track.lyricsId?.let { trackNames[it] }?.let { put(LYRICS, it) }
            if (track.instrument != MelodyInstrument.Vocal) put(INSTRUMENT, track.instrument.name)
        }
        return writeTrackText(track, track.notations.map { linesOf(it, time) }, names, properties)
    }

    /** Writes [phrase] as the jianpu [readNotation] reads, with measures cut by [time]. */
    fun writeNotation(phrase: Phrase, time: TimeSignature) = linesOf(phrase, time).toLines().joinToString("\n")

    private fun linesOf(phrase: Phrase, time: TimeSignature): NotationLines {
        val notes = phrase.notes
        val pickupCount = pickupCountOf(notes.map { it.beats.ticks }, phrase.downbeat)
        // the slur mark after note [index], where a run of legato notes opens or the note it is held into closes it
        fun slurMarksOf(index: Int): List<String> {
            val isSlurred = notes[index].articulation == Articulation.Legato
            val wasSlurred = index > 0 && notes[index - 1].articulation == Articulation.Legato
            return listOfNotNull(when {
                isSlurred && !wasSlurred -> SLUR_OPEN
                !isSlurred && wasSlurred -> SLUR_CLOSE
                else -> null
            })
        }
        var unwritten = 0
        return NotationLines(
            notationId = phrase.notationId,
            name = phrase.name,
            pickup = notes.take(pickupCount).takeIf { it.isNotEmpty() }?.let { pickup ->
                pickup.flatMapIndexed { index, note ->
                    writeNote(note.interval, note.beats.ticks, QUARTER.ticks, false) + slurMarksOf(index)
                }.joinToString(" ")
            },
            measures = writeMeasures(notes.withIndex().drop(pickupCount), time.measure, { it.value.beats.ticks }) { (index, note), ticks, isContinuation ->
                // a slur mark follows the last piece of its note
                if (!isContinuation) unwritten = note.beats.ticks
                unwritten -= ticks
                writeNote(note.interval, ticks, QUARTER.ticks, isContinuation) + if (unwritten == 0) slurMarksOf(index) else emptyList()
            },
            measuresPerLine = phrase.measuresPerLine,
        )
    }

    /**
     * Writes [ticks] of [interval] as jianpu tokens: the note, `-` for each further beat, and a tied note for what is left
     * of a beat. A [continuation] carries on a note already written, so it opens with a hold or a tie.
     */
    private fun writeNote(interval: Interval?, ticks: Int, beat: Int, continuation: Boolean): List<String> {
        val degree = interval?.let { writeInterval(it) } ?: REST_DEGREE
        val wholeBeats = ticks / beat
        val fraction = ticks % beat
        val tokens = mutableListOf<String>()
        if (interval == null) {
            repeat(wholeBeats) { tokens.add(REST_DEGREE) }
            tokens.addAll(writeFraction(REST_DEGREE, fraction, beat))
            return tokens
        }
        if (!continuation && wholeBeats == 1 && fraction == beat / 2) return listOf("$degree$DOT")
        if (wholeBeats > 0) {
            if (continuation) repeat(wholeBeats) { tokens.add(HOLD) }
            else {
                tokens.add(degree)
                repeat(wholeBeats - 1) { tokens.add(HOLD) }
            }
        }
        val fractionTokens = writeFraction(degree, fraction, beat)
        if (fractionTokens.isNotEmpty()) {
            if (tokens.isNotEmpty() || continuation) tokens.add(TIE)
            fractionTokens.forEachIndexed { index, token ->
                if (index > 0) tokens.add(TIE)
                tokens.add(token)
            }
        }
        return tokens
    }

    /** Writes [ticks] shorter than a [beat] as eighths and sixteenths of [degree], longest first. */
    private fun writeFraction(degree: String, ticks: Int, beat: Int) =
        fractionSuffixesOf(ticks, beat).map { "$degree$it" }

    /** Writes [interval] as its degree, with an octave mark for each octave from the middle one. */
    private fun writeInterval(interval: Interval): String {
        val semitones = interval.toMidi(key) - MIDDLE_C - key.majorTonic.value
        val octave = semitones.floorDiv(12)
        val marks = if (octave > 0) OCTAVE_UP.toString().repeat(octave) else OCTAVE_DOWN.toString().repeat(-octave)
        return writeDegree(semitones.mod(12)) + marks
    }
}

/** The measures on each line of a phrase when its text gives none. */
private const val MEASURES_PER_LINE = 4

private val NOTE = Regex("""^([#b]?)([0-7])([',]*)(\\{0,2})(\.?)$""")
private const val MIDDLE_C = 60
private const val LYRICS = "lyrics"
private const val HOLD = "-"
private const val TIE = "~"
private const val SLUR_OPEN = "("
private const val SLUR_CLOSE = ")"
private const val REST_DEGREE = "0"
private const val OCTAVE_UP = '\''
private const val OCTAVE_DOWN = ','
