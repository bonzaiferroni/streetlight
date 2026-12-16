package streetlight.model.music.ui

import streetlight.model.music.Articulation
import streetlight.model.music.Beats
import streetlight.model.music.Chord
import streetlight.model.music.Drum
import streetlight.model.music.DrumHit
import streetlight.model.music.Dynamic
import streetlight.model.music.Key
import streetlight.model.music.NotationId
import streetlight.model.music.SectionId
import streetlight.model.music.StrumReach
import streetlight.model.music.StrumStroke
import streetlight.model.music.TimeSignature
import streetlight.model.music.TrackId
import streetlight.model.music.TrackType
import streetlight.model.music.sound.SynthInstrument

/**
 * The [target] of a song unfolded into [tracks] over a grid of [measureCount] measures after a [pickup], tick 0 at the
 * target's first downbeat.
 */
data class MusicSource(
    val name: String,
    val target: MusicTarget,
    val pickup: Beats,
    val measureCount: Int,
    val tracks: List<TrackSource>,
    val time: TimeSignature,
    val key: Key,
    val bpm: Int,
    val capo: Int?,
) {
    /** The track of the [target], `null` when it holds none. */
    val targetTrack get() = tracks.firstOrNull { it.trackId == target.trackId }

    /** The chord track accompanying the [target], `null` for none. */
    val chordTrack get() = tracks.firstOrNull { it.trackType == TrackType.Chords && it.trackId != target.trackId }

    /** The ticks from the first downbeat to the end. */
    val duration get() = measureCount * time.measure.ticks

    val secondsPerTick get() = 60.0 / bpm / time.pulse.ticks

    /** The tick measure [index] starts at, measure 0 the pickup that ends at the first downbeat. */
    fun measureTickOf(index: Int) = if (index == 0) -pickup.ticks else (index - 1) * time.measure.ticks

    /** The beats of measure [index], measure 0 the pickup. */
    fun measureBeatsOf(index: Int) = if (index == 0) pickup else time.measure
}

/**
 * A track of a [MusicSource], as its parts:
 * - [events], sorted by tick
 * - [measures], parallel to the grid: index 0 the pickup, empty when there is none, then a span for each measure,
 *   together tiling [events] by index, each event in the measure that holds its tick
 * - [notations], in order of start, each arrangement ahead of the spans it holds, which fall within its ticks; those that
 *   are not arrangements tile the ticks the track plays, back to back but for an arrangement's wait
 */
data class TrackSource(
    val trackId: TrackId,
    val name: String,
    val events: List<NotationEvent>,
    val measures: List<MeasureSpan>,
    val notations: List<NotationSpan>,
    val layout: NotationLayout,
    val trackType: TrackType,
    val capo: Int?,
    /** What sounds the track's notes, `null` for a track with none to sound. */
    val synthInstrument: SynthInstrument?,
)

sealed interface NotationEvent {
    val tick: Int
    val beats: Beats
    val notationId: NotationId
    val index: Int
    val sectionId: SectionId?

    /** How long it sounds, its whole [beats] unless it says otherwise. */
    val held: Beats get() = beats

    /** The loudness it is played at, `null` for one that has none. */
    val dynamic: Dynamic? get() = null

    /** The key that stands for it as a single line, a chord's root, `null` for none. */
    val midi: Int? get() = null
}

/**
 * A note at [midi], or a rest when it is `null`, written [beats] long and sounding for [held] of them, marked with its own
 * [articulation] when it has one.
 */
data class NoteEvent(
    override val midi: Int?,
    override val tick: Int,
    override val beats: Beats,
    override val held: Beats,
    val articulation: Articulation?,
    override val dynamic: Dynamic,
    override val notationId: NotationId,
    override val index: Int,
    override val sectionId: SectionId?,
): NotationEvent

data class DrumEvent(
    val drum: Drum,
    val hit: DrumHit?,
    override val tick: Int,
    override val beats: Beats,
    override val notationId: NotationId,
    override val index: Int,
    override val sectionId: SectionId?,
): NotationEvent

/**
 * A [chord] sounding at [midis], root first, played by its [strokes] in order, or a rest with none when it is `null`; a
 * voice follows it on its root.
 */
data class ChordEvent(
    val chord: Chord?,
    val midis: List<Int>,
    val strokes: List<ChordStroke>,
    override val tick: Int,
    override val beats: Beats,
    override val dynamic: Dynamic,
    override val notationId: NotationId,
    override val index: Int,
    override val sectionId: SectionId?,
): NotationEvent {
    override val midi get() = midis.firstOrNull()
}

/** A [stroke] of a chord at [tick], striking the strings of its [reach]. */
data class ChordStroke(
    val tick: Int,
    val stroke: StrumStroke,
    val reach: StrumReach,
)

data class VocalEvent(
    val text: String?,
    override val tick: Int,
    override val beats: Beats,
    override val notationId: NotationId,
    override val index: Int,
    override val sectionId: SectionId?,
): NotationEvent

/** The [lines] a track is drawn in, tiling the measures it plays by index, within [window]. */
data class NotationLayout(
    val lines: List<MeasureLine>,
    val window: StaffWindow,
)

data class MeasureLine(
    val measureStart: Int,
    val measureEnd: Int,
)

data class MeasureSpan(
    val eventStart: Int,
    val eventEnd: Int,
)

/**
 * A time a track plays [notationId], shown as [label], for [ticks] from its first downbeat at [start], with [pickup]
 * before it, as section [sectionId] when it plays within one. A notation is at [level] 0, and an arrangement one level
 * above the highest it holds.
 */
data class NotationSpan(
    val notationId: NotationId,
    val label: String,
    val start: Int,
    val ticks: Int,
    val pickup: Beats,
    val level: Int,
    val sectionId: SectionId? = null,
) {
    /** Whether this span plays an arrangement. */
    val isArrangement get() = level > 0

    /** Whether [event] is one this span plays, its pickup included. */
    fun holds(event: NotationEvent) = event.notationId == notationId && event.tick in start - pickup.ticks until start + ticks
}
