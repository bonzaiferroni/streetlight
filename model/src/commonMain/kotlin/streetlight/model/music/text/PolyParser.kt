package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MusicId
import streetlight.model.music.NotationId
import streetlight.model.music.Passage
import streetlight.model.music.PolyInstrument
import streetlight.model.music.PolyNote
import streetlight.model.music.PolyTrack
import streetlight.model.music.TimeSignature
import streetlight.model.music.TrackId
import streetlight.model.music.end

/**
 * The parser of a poly track's ABC, its letters raised and lowered by the signature of [key].
 *
 * A note is a letter, `C` the middle C and `c` the one above it, and each `'` or `,` after it moves it an octave up or
 * down. `^`, `_` or `=` before it makes it sharp, flat or natural, as it does each note of its letter after it in the
 * line. A plain note is a quarter note long in every meter, and a number after it multiplies that, as `C2`, `C3/2` or
 * `C/`, each `/` alone a halving. `z` is a rest. Notes in brackets sound together for one length, as `[CEG]2`, and a
 * `-` after a note or chord ties it to the next of its pitch.
 *
 * `&` starts another line of notes from the start of its measure. The longest line fills the measure, and the others may
 * end early. The notes before the first bar line of a passage are its pickup. A token that cannot be read is reported
 * and skipped, as is a note that sounds over another of its pitch.
 *
 * The track's `-instrument:` property names its [PolyInstrument], a piano when left out.
 */
class PolyParser(
    private val key: Key,
) {
    private val signature = signatureOf(key)

    /**
     * Reads the poly track [trackId] of the music [musicId], named [name], from [text], with measures checked against
     * [time] and the music's sections found in [names].
     */
    fun read(
        trackId: TrackId,
        musicId: MusicId,
        name: String,
        text: String,
        time: TimeSignature,
        names: SectionNames,
    ): NotationParse<PolyTrack> {
        val errors = mutableListOf<NotationError>()
        val trackText = readTrackText(text, errors, names, setOf(INSTRUMENT))
        val passages = trackText.notations.map { readNotation(it, time, errors) }
        val instrument = trackText.instrumentOf(PolyInstrument.entries, errors) ?: PolyInstrument.Piano
        val track = PolyTrack(
            trackId, musicId, name, passages, trackText.arrangements, trackText.sections, trackText.capo, instrument,
        )
        return NotationParse(track, errors)
    }

    /** Reads the notation [notationId] named [name] from [text], the lines of its measures alone, checked against [time]. */
    fun readNotation(notationId: NotationId, name: String?, text: String, time: TimeSignature): NotationParse<Passage> {
        val errors = mutableListOf<NotationError>()
        return NotationParse(readNotation(notationTextOf(notationId, name, text, errors), time, errors), errors)
    }

    private fun readNotation(notation: NotationText, time: TimeSignature, errors: MutableList<NotationError>): Passage {
        val segments = notation.toSegments()
        val reader = PassageReader(errors)
        val downbeat = segments.pickup?.let { segment ->
            val ticks = reader.read(segment, 0)
            pickupProblemOf(ticks, time)?.let { errors.add(NotationError(segment.line, it)) }
            ticks
        } ?: 0
        // each measure starts on the grid, so one that does not add up leaves those after it in place
        var end = downbeat
        segments.measures.forEachIndexed { index, segment ->
            val start = downbeat + index * time.measure.ticks
            val ticks = reader.read(segment, start)
            measureProblemOf(ticks, index == segments.measures.lastIndex, time)?.let { errors.add(NotationError(segment.line, it)) }
            end = start + ticks
        }
        val notes = reader.finish()
        return Passage(
            notationId = notation.notationId,
            name = notation.name,
            notes = notes.sortedWith(compareBy({ it.start }, { it.midi }))
                .map { PolyNote(Beats(it.start - downbeat), Interval.ofMidi(it.midi, key), Beats(it.end - it.start)) },
            length = Beats(maxOf(end, notes.maxOfOrNull { it.end } ?: 0) - downbeat),
            downbeat = Beats(downbeat),
            measuresPerLine = measuresPerLineOf(notation.lines, MEASURES_PER_LINE),
            dynamic = notation.dynamic,
        )
    }

    /** A note at [midi] from [start] to [end] ticks after the first of its passage, as text reads or writes it. */
    private data class Span(val midi: Int, val start: Int, val end: Int)

    /** The notes of a passage as its segments are read in order, reporting into [errors]. */
    private inner class PassageReader(private val errors: MutableList<NotationError>) {
        private val notes = mutableListOf<Span>()

        // the notes tied to one not yet read, each with the line it was read on
        private val ties = mutableMapOf<Span, Int>()

        /** Reads [segment] from the tick [segmentStart], returning the ticks its longest line fills. */
        fun read(segment: SegmentText, segmentStart: Int): Int {
            fun error(message: String) = errors.add(NotationError(segment.line, message))
            var accidentals = signature.toMutableMap()
            var tick = segmentStart
            var end = segmentStart
            for (match in TOKEN.findAll(segment.text)) {
                val token = match.value
                if (token == LINE_MARK) {
                    accidentals = signature.toMutableMap()
                    tick = segmentStart
                    continue
                }
                val group = GROUP.matchEntire(token)
                val ticks = group?.let { ticksOf(it.groupValues[2]) }
                if (group == null || ticks == null) {
                    error("Unknown note $token")
                    continue
                }
                val isTied = group.groupValues[3].isNotEmpty()
                NOTE.findAll(group.groupValues[1]).forEach { note ->
                    val span = Span(readPitch(note, accidentals), tick, tick + ticks)
                    if (!add(span, isTied, segment.line)) error("${note.value} sounds over itself")
                }
                tick += ticks
                end = maxOf(end, tick)
            }
            // a tie may reach past the end of the segment, but not be left within it
            closeTies { it.end < end }
            return end - segmentStart
        }

        /** Reports each tie left open, returning the notes read. */
        fun finish(): List<Span> {
            closeTies { true }
            return notes
        }

        private fun closeTies(isClosed: (Span) -> Boolean) {
            ties.keys.filter(isClosed).forEach { span ->
                errors.add(NotationError(ties.remove(span) ?: 0, "A tie with no note of its pitch after it"))
            }
        }

        /** Adds [span], or extends the note tied to it, returning whether nothing at its pitch was in its way. */
        private fun add(span: Span, isTied: Boolean, line: Int): Boolean {
            val tied = ties.keys.firstOrNull { it.midi == span.midi && it.end == span.start }
            if (notes.any { it.midi == span.midi && it.start < span.end && span.start < it.end }) return false
            val note = tied?.copy(end = span.end) ?: span
            tied?.let {
                notes.remove(it)
                ties.remove(it)
            }
            notes.add(note)
            if (isTied) ties[note] = line
            return true
        }
    }

    /** The MIDI number of the note [match] found, its accidental or else the one in force, which it sets in [accidentals]. */
    private fun readPitch(match: MatchResult, accidentals: MutableMap<Diatonic, Int>): Int {
        val (mark, letter, octaves) = match.destructured
        val diatonic = Diatonic.entries.first { it.letter == letter.single().uppercaseChar() }
        when (mark) {
            SHARP -> accidentals[diatonic] = 1
            FLAT -> accidentals[diatonic] = -1
            NATURAL -> accidentals[diatonic] = 0
        }
        val octave = octaves.count { it == OCTAVE_UP } - octaves.count { it == OCTAVE_DOWN } +
            if (letter.single().isLowerCase()) 1 else 0
        return MIDDLE_C + diatonic.pitch + accidentals.getValue(diatonic) + octave * 12
    }

    /** The ticks of the length [text] after a note, `null` when it is not a whole number of them. */
    private fun ticksOf(text: String): Int? {
        val (count, slashes, divisor) = LENGTH.matchEntire(text)?.destructured ?: return null
        if (slashes.length > 1 && divisor.isNotEmpty()) return null
        val ticks = QUARTER.ticks * (count.toIntOrNull() ?: 1)
        val parts = divisor.toIntOrNull() ?: (1 shl slashes.length)
        return if (parts == 0 || ticks == 0 || ticks % parts != 0) null else ticks / parts
    }

    /** Writes [track] as the ABC [read] reads, with measures cut by [time] and sections named by [names]. */
    fun write(track: PolyTrack, time: TimeSignature, names: SectionNames): String {
        val properties = if (track.instrument == PolyInstrument.Piano) emptyMap() else mapOf(INSTRUMENT to track.instrument.name)
        return writeTrackText(track, track.notations.map { linesOf(it, time) }, names, properties)
    }

    /** Writes [passage] as the ABC [readNotation] reads, with measures cut by [time]. */
    fun writeNotation(passage: Passage, time: TimeSignature) = linesOf(passage, time).toLines().joinToString("\n")

    private fun linesOf(passage: Passage, time: TimeSignature): NotationLines {
        val hands = handsOf(passage.notes).map { notes -> notes.map { Span(it.interval.toMidi(key), it.start.ticks, it.end.ticks) } }
        val length = passage.length.ticks
        return NotationLines(
            notationId = passage.notationId,
            name = passage.name,
            pickup = passage.downbeat.ticks.takeIf { it > 0 }?.let { writeSegment(hands, -it, 0) },
            measures = (0 until length step time.measure.ticks).map { start ->
                writeSegment(hands, start, minOf(start + time.measure.ticks, length))
            },
            measuresPerLine = passage.measuresPerLine,
        )
    }

    /** Notes of one start and end in a segment, written as one, [isTied] when they carry on past it. */
    private data class Chord(val start: Int, val end: Int, val isTied: Boolean)

    /** Writes what [hands] sound from [start] to [end], each hand on lines of its own, the higher first. */
    private fun writeSegment(hands: List<List<Span>>, start: Int, end: Int): String {
        val lines = hands.flatMap { segmentLinesOf(it, start, end) }.ifEmpty { listOf(SegmentLine(start)) }
        lines.first().restTo(end)
        return lines.joinToString(" $LINE_MARK ") { it.tokens.joinToString(" ") }
    }

    /**
     * The lines of what [spans] sound from [start] to [end]: notes that start and end together as a chord, each on the
     * first line with room for it, the highest first.
     */
    private fun segmentLinesOf(spans: List<Span>, start: Int, end: Int): List<SegmentLine> {
        val chords = spans.filter { it.start < end && it.end > start }
            .groupBy({ Chord(maxOf(it.start, start), minOf(it.end, end), it.end > end) }, { it.midi })
            .entries.sortedWith(compareBy({ it.key.start }, { -it.value.max() }))
        val lines = mutableListOf<SegmentLine>()
        for ((chord, midis) in chords) {
            val line = lines.firstOrNull { it.tick <= chord.start } ?: SegmentLine(start).also { lines.add(it) }
            line.add(chord, midis.sorted())
        }
        return lines
    }

    /** A line of notes of a segment as it is written, filled up to [tick]. */
    private inner class SegmentLine(var tick: Int) {
        val tokens = mutableListOf<String>()
        private val accidentals = signature.toMutableMap()

        fun add(chord: Chord, midis: List<Int>) {
            restTo(chord.start)
            val pitches = midis.map { writePitch(it, accidentals) }
            val notes = pitches.singleOrNull() ?: pitches.joinToString("", "[", "]")
            tokens.add(notes + writeLength(chord.end - chord.start) + if (chord.isTied) TIE else "")
            tick = chord.end
        }

        fun restTo(end: Int) {
            if (end <= tick) return
            tokens.add(REST + writeLength(end - tick))
            tick = end
        }
    }

    /** Writes [midi] as its letter and octave, with an accidental where it differs from the one in force in [accidentals]. */
    private fun writePitch(midi: Int, accidentals: MutableMap<Diatonic, Int>): String {
        val (diatonic, accidental) = spellingOf(midi)
        val mark = when {
            accidentals[diatonic] == accidental -> ""
            accidental > 0 -> SHARP
            accidental < 0 -> FLAT
            else -> NATURAL
        }
        accidentals[diatonic] = accidental
        val octave = (midi - accidental - MIDDLE_C).floorDiv(12)
        return mark + if (octave > 0) diatonic.letter.lowercaseChar() + OCTAVE_UP.toString().repeat(octave - 1)
        else diatonic.letter + OCTAVE_DOWN.toString().repeat(-octave)
    }

    /**
     * The letter [midi] is spelled on and its accidental: as the signature has it, else a natural, else the degree of the
     * scale it raises or lowers.
     */
    private fun spellingOf(midi: Int): Spelling {
        fun degreeAt(pitch: Int) = signature.entries.firstOrNull { (letter, accidental) ->
            (letter.pitch + accidental - pitch).mod(12) == 0
        }?.let { Spelling(it.key, it.value) }
        degreeAt(midi)?.let { return it }
        Diatonic.entries.firstOrNull { it.pitch == midi.mod(12) }?.let { return Spelling(it, 0) }
        val change = if ((midi - key.majorTonic.value).mod(12) in RAISED_DEGREES) 1 else -1
        return degreeAt(midi - change)?.let { it.copy(accidental = it.accidental + change) } ?: error("No degree beside $midi")
    }

    /** A pitch as [letter] raised by [accidental] semitones. */
    private data class Spelling(val letter: Diatonic, val accidental: Int)

    /** Writes [ticks] as the length after a note, nothing for a quarter note. */
    private fun writeLength(ticks: Int): String {
        val shared = gcd(ticks, QUARTER.ticks)
        val count = ticks / shared
        val parts = QUARTER.ticks / shared
        return when {
            parts == 1 -> if (count == 1) "" else "$count"
            count == 1 -> if (parts == 2) "/" else "/$parts"
            else -> "$count/$parts"
        }
    }
}

/** The measures on each line of a passage when its text gives none. */
private const val MEASURES_PER_LINE = 4

private const val MIDDLE_C = 60

/** The semitones above the major tonic spelled as a raised degree, the others between degrees as a lowered one. */
private val RAISED_DEGREES = setOf(1, 6, 8)

private const val LINE_MARK = "&"
private const val REST = "z"
private const val TIE = "-"
private const val SHARP = "^"
private const val FLAT = "_"
private const val NATURAL = "="
private const val OCTAVE_UP = '\''
private const val OCTAVE_DOWN = ','

private const val NOTE_PATTERN = """[\^_=]?[A-Ga-g][',]*"""
private const val LENGTH_PATTERN = """[0-9]{0,3}/*[0-9]{0,3}"""
private const val GROUP_PATTERN = """(\[(?:$NOTE_PATTERN)+\]|$NOTE_PATTERN|z)($LENGTH_PATTERN)(-?)"""

/** A note, chord or rest with its length and its tie. */
private val GROUP = Regex(GROUP_PATTERN)

/** A [GROUP], a line mark, or what can be read as neither. */
private val TOKEN = Regex("""$GROUP_PATTERN|&|\S+""")
private val NOTE = Regex("""([\^_=]?)([A-Ga-g])([',]*)""")
private val LENGTH = Regex("""([0-9]*)(/*)([0-9]*)""")
