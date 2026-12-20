package streetlight.model.music.text

import streetlight.model.music.Beats
import streetlight.model.music.Drum
import streetlight.model.music.DrumBeat
import streetlight.model.music.DrumHit
import streetlight.model.music.DrumLane
import streetlight.model.music.Groove
import streetlight.model.music.Meter
import streetlight.model.music.NotationId
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class DrumParserTest {

    @Test
    fun `every hit of a groove is kept, on sixteenths or triplets`() = repeat(1000) { seed ->
        val random = Random(seed)
        val meter = METERS.random(random)
        val measures = random.nextInt(1, 6)
        val lanes = Drum.entries.shuffled(random).take(random.nextInt(1, 5)).map { drum ->
            laneOf(drum, meter.measure * measures, SLOTS.random(random), random)
        }
        val groove = Groove(NotationId.random(), null, lanes)

        val written = DrumParser.writeNotation(groove, meter)
        val read = DrumParser.readNotation(groove.notationId, null, written, meter)

        assertEquals(emptyList(), read.errors, "seed $seed:\n$written")
        assertEquals(groove.length, read.value.length, "seed $seed:\n$written")
        assertEquals(groove.hits(), read.value.hits(), "seed $seed:\n$written")
    }

    @Test
    fun `a drum silent in the second line of a tab stays silent there`() {
        val text = """
            HH|x-x-|x-x-|
            SD|--o-|--o-|

            HH|x-x-|x-x-|
        """.trimIndent()
        val groove = DrumParser.readNotation(NotationId.random(), null, text, Meter(4, 4)).value

        assertEquals(Beats.of(16), groove.length)
        assertEquals(listOf(2, 6), groove.hits().filter { it.first == Drum.Snare }.map { it.second / Beats.of(1).ticks })
    }

    /** A lane as long as [length], each of its slots hit or rung through as [random] has it. */
    private fun laneOf(drum: Drum, length: Beats, slot: Beats, random: Random): DrumLane {
        val beats = mutableListOf<DrumBeat>()
        repeat(length.ticks / slot.ticks) {
            val last = beats.lastOrNull()
            if (random.nextInt(3) == 0) beats.add(DrumBeat(DrumHit.entries.random(random), slot))
            else if (last == null) beats.add(DrumBeat(null, slot))
            else beats[beats.lastIndex] = last.copy(beats = last.beats + slot)
        }
        return DrumLane(drum, beats)
    }

    /** Each hit as its drum, the tick it falls on and how it is struck. */
    private fun Groove.hits() = lanes.flatMap { lane ->
        lane.beats.runningFold(0) { tick, beat -> tick + beat.beats.ticks }
            .zip(lane.beats) { tick, beat -> beat.hit?.let { Triple(lane.drum, tick, it) } }
            .filterNotNull()
    }
}

private val METERS = listOf(Meter(4, 4), Meter(3, 4), Meter(6, 8))
private val SLOTS = listOf(Beats.of(1, 4), Beats.of(1, 3), Beats.of(1, 2))
