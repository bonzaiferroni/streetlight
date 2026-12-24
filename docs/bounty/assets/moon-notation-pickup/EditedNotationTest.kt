package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.ChordNote
import streetlight.model.music.ChordQuality
import streetlight.model.music.Chroma
import streetlight.model.music.Interval
import streetlight.model.music.Key
import streetlight.model.music.MelodyNote
import streetlight.model.music.Meter
import streetlight.model.music.Mode
import streetlight.model.music.NotationId
import streetlight.model.music.Passage
import streetlight.model.music.Phrase
import streetlight.model.music.Progression
import streetlight.model.music.addMeasure
import streetlight.model.music.addNote
import streetlight.model.music.removeNote
import streetlight.model.music.resizeNote
import streetlight.model.music.shiftNote
import streetlight.model.music.trimmedPickup
import streetlight.model.music.withPickupBeats
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Makes notations by the edits the canvas editors make, in an order drawn from a seed, and reads each back from its text. */
class EditedNotationTest {

    @Test
    fun `a melody edited on the canvas reads back from its text`() = forEachSeed { random, meter ->
        val measure = meter.measure
        var phrase = Phrase(NotationId.random(), null, listOf(MelodyNote(null, measure * 2)))
        repeat(random.nextInt(1, 9)) {
            val count = phrase.notes.count { it.interval != null }
            phrase = when (random.nextEdit(count)) {
                Edit.Add -> {
                    val padded = phrase.withPickupBeats(measure)
                    val tick = random.nextTick(1, (padded.length + padded.downbeat).ticks)
                    padded.addNote(tick, random.nextLength(), Interval(random.nextInt(-12, 24))).trimmedPickup()
                }
                Edit.Shift -> phrase.shiftNote(random.nextInt(count), random.nextTick(-8, 9 * SIXTEENTH)).trimmedPickup()
                Edit.Resize -> phrase.resizeNote(random.nextInt(count), random.nextLength())
                Edit.Remove -> phrase.removeNote(random.nextInt(count)).trimmedPickup()
                Edit.AddMeasure -> phrase.addMeasure(measure)
            }
        }
        val written = MelodyParser(C_MAJOR).writeNotation(phrase, meter)
        val read = MelodyParser(C_MAJOR).readNotation(phrase.notationId, null, written, meter)
        assertEquals(emptyList(), read.errors, written)
        assertEquals(
            onsetsOf(phrase.downbeat, phrase.notes.map { it.interval to it.beats }),
            onsetsOf(read.value.downbeat, read.value.notes.map { it.interval to it.beats }),
            "$written in $meter",
        )
    }

    @Test
    fun `a progression edited on the canvas reads back from its text`() = forEachSeed { random, meter ->
        val measure = meter.measure
        var progression = Progression(NotationId.random(), null, listOf(ChordNote(null, measure * 2)))
        repeat(random.nextInt(1, 9)) {
            val count = progression.notes.count { it.chord != null }
            progression = when (random.nextEdit(count)) {
                Edit.Add -> {
                    val padded = progression.withPickupBeats(measure)
                    val tick = random.nextTick(1, (padded.length + padded.downbeat).ticks)
                    padded.addNote(tick, random.nextLength(), random.nextChord()).trimmedPickup()
                }
                Edit.Shift -> progression.shiftNote(random.nextInt(count), random.nextTick(-8, 9 * SIXTEENTH)).trimmedPickup()
                Edit.Resize -> progression.resizeNote(random.nextInt(count), random.nextLength())
                Edit.Remove -> progression.removeNote(random.nextInt(count)).trimmedPickup()
                Edit.AddMeasure -> progression.addMeasure(measure)
            }
        }
        val written = ChordParser(C_MAJOR).writeNotation(progression, meter)
        val read = ChordParser(C_MAJOR).readNotation(progression.notationId, null, written, meter)
        assertEquals(emptyList(), read.errors, written)
        assertEquals(
            onsetsOf(progression.downbeat, progression.notes.map { it.chord to it.beats }),
            onsetsOf(read.value.downbeat, read.value.notes.map { it.chord to it.beats }),
            "$written in $meter",
        )
    }

    @Test
    fun `a passage edited on the canvas reads back from its text`() = forEachSeed { random, meter ->
        val measure = meter.measure
        var passage = Passage(NotationId.random(), null, emptyList(), measure * 2)
        repeat(random.nextInt(1, 12)) {
            val count = passage.notes.size
            passage = when (random.nextEdit(count)) {
                Edit.Add -> {
                    val start = random.nextTick(1 - measure.ticks / SIXTEENTH, passage.length.ticks)
                    passage.addNote(Beats(start), random.nextLength(), Interval(random.nextInt(-24, 24)), measure)
                }
                Edit.Shift -> passage.shiftNote(random.nextInt(count), random.nextTick(-8, 9 * SIXTEENTH), measure)
                Edit.Resize -> passage.resizeNote(random.nextInt(count), random.nextLength())
                Edit.Remove -> passage.removeNote(random.nextInt(count))
                Edit.AddMeasure -> passage.addMeasure(measure)
            }
        }
        val written = PolyParser(C_MAJOR).writeNotation(passage, meter)
        val read = PolyParser(C_MAJOR).readNotation(passage.notationId, null, written, meter)
        assertEquals(emptyList(), read.errors, written)
        assertEquals(passage, read.value.copy(measuresPerLine = passage.measuresPerLine), "$written in $meter")
    }

    private enum class Edit { Add, Shift, Resize, Remove, AddMeasure }

    /** Runs [block] for each of 2000 seeds, the seed named by a failure. */
    private fun forEachSeed(block: (Random, Meter) -> Unit) = repeat(2000) { seed ->
        val random = Random(seed)
        try {
            block(random, METERS.random(random))
        } catch (error: AssertionError) {
            throw AssertionError("seed $seed: ${error.message}", error)
        }
    }

    /** What sounds, each with its start from the downbeat and its length in ticks. */
    private fun onsetsOf(downbeat: Beats, notes: List<Pair<Any?, Beats>>): List<Triple<Any, Int, Int>> {
        var tick = -downbeat.ticks
        return notes.mapNotNull { (sound, beats) ->
            val start = tick
            tick += beats.ticks
            sound?.let { Triple(it, start, beats.ticks) }
        }
    }

    private fun Random.nextEdit(noteCount: Int) =
        if (noteCount == 0) Edit.Add else listOf(Edit.Add, Edit.Add, Edit.Add, Edit.Shift, Edit.Resize, Edit.Remove, Edit.AddMeasure).random(this)

    /** A tick on the sixteenths the editors snap to, from [firstSixteenth] until the tick [end]. */
    private fun Random.nextTick(firstSixteenth: Int, end: Int) = nextInt(firstSixteenth, end / SIXTEENTH) * SIXTEENTH
    private fun Random.nextLength() = Beats(nextInt(1, 9) * SIXTEENTH)
    private fun Random.nextChord() = Chord(Chroma.of(nextInt(12)), ChordQuality.Major, null, null, emptySet(), emptySet(), null)
}

private const val SIXTEENTH = Beats.TICKS_PER_BEAT / 4
private val C_MAJOR = Key(Chroma.of(0), Mode.Major)
private val METERS = listOf(Meter(4, 4), Meter(3, 4), Meter(6, 8))
