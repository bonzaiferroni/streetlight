package streetlight.model.music.ui

import streetlight.model.music.Articulation
import streetlight.model.music.Drum
import streetlight.model.music.Key
import streetlight.model.music.TimeSignature


/** The events of measure [index] of this track. */
fun TrackSource.eventsOf(index: Int) = events.subList(measures[index].eventStart, measures[index].eventEnd)

/** The indices of the events of this track sounding at [tick], each from its tick until it is no longer held. */
fun TrackSource.soundingIndicesOf(tick: Int) = events.indices
    .takeWhile { events[it].tick <= tick }
    .filter { tick < events[it].tick + events[it].held.ticks }

/** How far [event] falls across measure [index], from 0 at its start to 1 at its end. */
fun MusicSource.onsetOf(event: NotationEvent, index: Int) =
    (event.tick - measureTickOf(index)).toDouble() / measureBeatsOf(index).ticks

/** The weight of a mark through a measure: its barline, its middle, or another pulse. */
enum class MeasureMark { Bar, Half, Pulse }

/**
 * The mark [tick] ticks after a downbeat carries under [time], `null` for none: a [MeasureMark.Bar] on each downbeat, a
 * [MeasureMark.Half] at the middle of a measure that splits evenly on a pulse, and a [MeasureMark.Pulse] on each other
 * pulse. A measure of more than four pulses, whose grouping its time does not give, shows only its barlines.
 */
fun measureMarkOf(tick: Int, time: TimeSignature): MeasureMark? {
    val measureTicks = time.measure.ticks
    val pulseTicks = time.pulse.ticks
    val offset = tick.mod(measureTicks)
    val pulses = measureTicks / pulseTicks
    return when {
        offset == 0 -> MeasureMark.Bar
        offset % pulseTicks != 0 || pulses > MAX_MARKED_PULSES -> null
        pulses % 2 == 0 && offset == measureTicks / 2 -> MeasureMark.Half
        else -> MeasureMark.Pulse
    }
}

/** The value written for [ticks], the longest that fits. */
fun noteValueOf(ticks: Int) = NoteValue.entries.firstOrNull { it.ticks <= ticks } ?: NoteValue.Sixteenth

/** Whether [ticks] wants a dot on its value for the half more. */
fun isDottedOf(ticks: Int) = ticks * 2 >= noteValueOf(ticks).ticks * 3

/** Whether [midi] sits between two degrees of the scale of [key]. */
fun isRaisedOf(midi: Int, key: Key) = (midi - key.majorTonic.value).mod(12) in RAISED_SEMITONES

/** The staff step [drum] is written on, counted from C of octave 0. */
fun staffStepOf(drum: Drum) = when (drum) {
    Drum.Kick -> 38
    Drum.Snare -> 42
    Drum.Tom -> 44
    Drum.Ride -> 45
    Drum.HiHat -> 46
    Drum.Crash -> 47
    Drum.Sticks -> 48
}

/** The head [drum] is written with. */
fun headShapeOf(drum: Drum) = when (drum) {
    Drum.Kick, Drum.Snare, Drum.Tom -> HeadShape.Round
    Drum.HiHat, Drum.Crash, Drum.Ride, Drum.Sticks -> HeadShape.Cross
}

/** The ledger lines a note reaching from [lowest] to [highest] wants, one on each line between it and the staff. */
fun ledgersOf(lowest: Int, highest: Int) =
    (STAFF_HIGH + 2..highest step 2).toList() + (STAFF_LOW - 2 downTo lowest step 2).toList()

/** The measures this span fills, [measureTicks] long, the first downbeat of the source leading with the pickup. */
fun NotationSpan.measureLineOf(measureTicks: Int): MeasureLine {
    // measure 0 is the pickup, so the span's first measure follows the measures before it
    val first = start / measureTicks + 1
    val end = first + (ticks + measureTicks - 1) / measureTicks
    return MeasureLine(if (first == 1) 0 else first, end)
}

/** A slur over the notes of a track from the event at [start] to the one at [end], by index in its events. */
data class Slur(
    val start: Int,
    val end: Int,
)

/** The slurs of this track, each from a note marked [Articulation.Legato] to the first unmarked note after it. */
fun TrackSource.slursOf(): List<Slur> {
    val slurs = mutableListOf<Slur>()
    var start: Int? = null
    events.forEachIndexed { index, event ->
        if (event !is NoteEvent) return@forEachIndexed
        val isSlurred = event.articulation == Articulation.Legato
        if (isSlurred && start == null) start = index
        if (!isSlurred) {
            start?.let { slurs.add(Slur(it, index)) }
            start = null
        }
    }
    return slurs
}

private const val MAX_MARKED_PULSES = 4
