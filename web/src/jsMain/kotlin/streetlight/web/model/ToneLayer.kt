package streetlight.web.model

import streetlight.model.music.Drum
import streetlight.model.music.DrumHit
import streetlight.model.music.Dynamic
import streetlight.model.music.Key
import streetlight.model.music.Music
import streetlight.model.music.StrumStroke
import streetlight.model.music.TimeSignature
import streetlight.model.music.TrackClip
import streetlight.model.music.TrackId
import streetlight.model.music.TrackType
import streetlight.model.music.sound.SynthInstrument
import streetlight.model.music.sound.brushed
import streetlight.model.music.toGuitarMidi
import streetlight.model.music.ui.ChordEvent
import streetlight.model.music.ui.DrumEvent
import streetlight.model.music.ui.MusicSource
import streetlight.model.music.ui.NotationEvent
import streetlight.model.music.ui.NoteEvent
import streetlight.model.music.ui.VocalEvent
import kotlin.math.sqrt

/** The [tones] of a layer of sound, in the order they start. */
data class ToneLayer(
    val tones: List<Tone>,
) {
    /** Whether the layer sounds at all. */
    val isNotEmpty get() = tones.isNotEmpty()

    /** The tick of the first sound, or `null` when there is none. */
    val firstTick get() = tones.minOfOrNull { it.startTick }
}

/** The seconds a tick of this music lasts at its tempo. */
val Music.secondsPerTick get() = 60.0 / bpm / time.pulse.ticks

/** A sound of a [ToneLayer], from [startTick] to [endTick] at [volume], an amplitude, 1 for a melody at mezzo-forte. */
sealed interface Tone {
    val startTick: Int
    val endTick: Int
    val volume: Double
}

/**
 * The MIDI numbers of [midi] sounding together on [instrument], struck at [strike] from 0 to 1 in the direction of
 * [stroke], from [startTick] for [ticks], or each for its own of [noteTicks], the longest [ticks].
 */
class NoteTone(
    override val startTick: Int,
    val ticks: Int,
    val midi: List<Int>,
    val instrument: SynthInstrument,
    val strike: Double,
    override val volume: Double,
    val stroke: StrumStroke = StrumStroke.Down,
    val noteTicks: List<Int> = midi.map { ticks },
) : Tone {
    override val endTick get() = startTick + ticks
}

/** [drum] struck at [startTick], a sound with no length. */
class DrumTone(
    override val startTick: Int,
    val drum: Drum,
    override val volume: Double,
) : Tone {
    override val endTick get() = startTick
}

/** The volume a hit of a drum sounds at. */
val DrumHit.volume get() = when (this) {
    DrumHit.Accent -> 1.0
    DrumHit.Normal -> 1.0 / 1.3
    DrumHit.Ghost -> 0.4 / 1.3
}

/** The volume a note at this dynamic sounds at, beside one at mezzo-forte. */
private val Dynamic.volume get() = strike / Dynamic.MezzoForte.strike

/** [midis] held by a voice for a measure of [time], three measures before the downbeat, to give the pitch to start on. */
fun guideLayerOf(time: TimeSignature, midis: List<Int>): ToneLayer {
    val measure = time.measure.ticks
    val tone = NoteTone(-3 * measure, measure, midis, SynthInstrument.Voice, Dynamic.MezzoForte.strike, MELODY_VOLUME)
    return ToneLayer(listOf(tone))
}

/**
 * Sticks counting two measures of [time] before the downbeat, then clicking every pulse through the first [ticks]
 * while [isClickOn].
 *
 * The count runs at half the pace of the pulse, then on it: the first measure on each half when its pulses split in
 * two, as "1… 2…" in 4/4, or on its downbeat alone, as in 3/4 or 6/8; the second on every pulse.
 */
fun drummerLayerOf(time: TimeSignature, ticks: Int, isClickOn: Boolean): ToneLayer {
    val measure = time.measure.ticks
    val pulse = time.pulse.ticks
    val pulses = measure / pulse
    val firstMeasure = if (pulses > 2 && pulses % 2 == 0) listOf(0, measure / 2) else listOf(0)
    val secondMeasure = List(pulses) { measure + it * pulse }
    val count = (firstMeasure + secondMeasure).map { it - 2 * measure }
    val click = if (isClickOn) (0 until ticks step pulse).toList() else emptyList()
    val drums = (count + click).map { tick ->
        DrumTone(tick, Drum.Sticks, if (tick % measure == 0) DrumHit.Accent.volume else DrumHit.Normal.volume)
    }
    return ToneLayer(drums)
}

/**
 * The tones of the tracks [trackIds] of this source, with both capos applied. A track or notation bound in [clips]
 * sounds no tones, as its clip plays in its place: a notation or arrangement silences each notation that starts within it,
 * and a whole track's clip silences the track in a source of the song.
 */
fun MusicSource.musicTonesOf(
    trackIds: Collection<TrackId>,
    clips: Collection<TrackClip> = emptyList(),
): List<ToneLayer> = tracks.filter { it.trackId in trackIds }.map { track ->
    val trackClips = clips.filter { it.trackId == track.trackId }
    if (target.notationId == null && trackClips.any { it.notationId == null }) return@map ToneLayer(emptyList())
    val clipped = track.notations.filter { span -> trackClips.any { it.notationId == span.notationId } }
    val silenced = track.notations.filter { span -> !span.isArrangement && clipped.any { span.start in it.start until it.start + it.ticks } }
    val capo = (capo ?: 0) + (track.capo ?: 0)
    val heard = track.events.filter { event -> silenced.none { it.holds(event) } }
    val noteVolume = if (track.trackType == TrackType.Poly) POLY_VOLUME else MELODY_VOLUME
    ToneLayer(heard.flatMap { tonesOf(it, key, capo, track.synthInstrument, noteVolume) })
}

/** The first pitched tone of the track [trackId] of this source, with both capos applied, or `null` for none. */
fun MusicSource.firstToneOf(trackId: TrackId): NoteTone? =
    musicTonesOf(listOf(trackId)).firstOrNull()?.tones?.filterIsInstance<NoteTone>()?.firstOrNull()

/**
 * The tones [event] sounds in [key] raised [capo] semitones, its notes on [instrument] and a single one at [noteVolume]: one
 * for each stroke of a chord, and none for a rest or a syllable.
 */
private fun tonesOf(
    event: NotationEvent,
    key: Key,
    capo: Int,
    instrument: SynthInstrument?,
    noteVolume: Double,
): List<Tone> = when (event) {
    is NoteEvent -> listOfNotNull(event.midi?.let { midi ->
        instrument?.let {
            NoteTone(event.tick, event.held.ticks, listOf(midi + capo), it, event.dynamic.strike, noteVolume * event.dynamic.volume)
        }
    })
    is ChordEvent -> {
        val strings = event.chord?.toGuitarMidi(key).orEmpty().map { it + capo }
        instrument?.let { strumTonesOf(event, strings, it) }.orEmpty()
    }
    is DrumEvent -> listOfNotNull(event.hit?.let { DrumTone(event.tick, event.drum, it.volume) })
    is VocalEvent -> emptyList()
}

/**
 * The tone of each stroke of [event] over the [strings] of its chord, lowest first, on [instrument]. A string rings until
 * a stroke strikes it again or the chord ends.
 */
private fun strumTonesOf(event: ChordEvent, strings: List<Int>, instrument: SynthInstrument): List<NoteTone> {
    val endTick = event.tick + event.beats.ticks
    return event.strokes.mapIndexed { index, (tick, stroke, reach) ->
        val struck = reach.stringsOf(strings)
        val laterStrokes = event.strokes.drop(index + 1)
        val noteTicks = struck.map { string ->
            (laterStrokes.firstOrNull { string in it.reach.stringsOf(strings) }?.tick ?: endTick) - tick
        }
        // a tone's volume is shared by its notes, so a stroke of fewer strings takes only their share of it
        val share = sqrt(struck.size.toDouble() / strings.size)
        val struckInstrument = if (reach.isBrushed) instrument.brushed else instrument
        NoteTone(
            tick, noteTicks.max(), struck, struckInstrument, event.dynamic.strike * reach.strength,
            CHORD_VOLUME * event.dynamic.volume * reach.strength * share, stroke, noteTicks,
        )
    }
}

// a melody sounds over the chords beneath it
private const val MELODY_VOLUME = 1.0
private const val CHORD_VOLUME = 2.0 / 3
// each note of a poly track sounds alone, so this leaves room for many at once
private const val POLY_VOLUME = 1.0 / 2
