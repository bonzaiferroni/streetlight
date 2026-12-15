package streetlight.web.model

import streetlight.model.music.Beats
import streetlight.model.music.Drift
import streetlight.model.music.TrackType
import streetlight.model.music.ui.ChordEvent
import streetlight.model.music.ui.NotationEvent
import streetlight.model.music.ui.TrackSource
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * A note as it was sung: its onset [time] ticks from where the notation places it, held [ticks], at [pitch] cents from
 * its sounding pitch, folded within half an octave so a part sung an octave away scores on its notes, `null` for a
 * chord, whose pitch is not read.
 */
data class NoteFeedback(
    val time: Int,
    val pitch: Double?,
    val ticks: Int,
)

/** The drift of a take sung to [track] counting [pulse], from its [feedback], parallel to its events. */
fun driftOf(track: TrackSource, feedback: List<NoteFeedback?>, pulse: Beats): Drift {
    val notes = track.events.indices.filter { track.events[it].isScored }.map { feedback[it] }
    val sung = notes.filterNotNull()
    val pitches = sung.mapNotNull { it.pitch }
    return Drift(
        pitch = if (pitches.isEmpty()) null else pitches.map { abs(it) / 100 }.average(),
        timing = if (sung.isEmpty()) 0.0 else sung.map { abs(it.time).toDouble() / pulse.ticks }.average(),
        missed = if (notes.isEmpty()) 0.0 else (notes.size - sung.size).toDouble() / notes.size,
    )
}

/** Whether a take is scored against this event: a note or a chord on its root, not a rest, a drum or a syllable. */
val NotationEvent.isScored get() = midi != null

/** Whether a take sung to this track can be scored: not a poly track, as a take is read as one note or chord at a time. */
val TrackSource.isScorable get() = trackType != TrackType.Poly

/** The pitch classes of this event's chord raised [capo] semitones to sound, or `null` when it is no chord. */
private fun NotationEvent.chordClassesOf(capo: Int) =
    (this as? ChordEvent)?.midis?.takeIf { it.isNotEmpty() }?.map { (it + capo).mod(12) }?.distinct()

/** The rms below which a frame of [analyzer] plays no chord, as a share of how loud the take plays out. */
private fun quietRmsOf(analyzer: MusicAnalyzer) = analyzer.loudRms * QUIET_SHARE

/** The share of the energy of [chroma], of unit length, on the pitch classes [classes], from 0 to 1. */
private fun matchOf(chroma: DoubleArray, classes: List<Int>) = classes.sumOf { chroma[it] * chroma[it] }

/**
 * Whether [chroma], of a frame as loud as [rms], plays the chord of [classes], root first: no quieter than [quietRms],
 * its energy on them and its root present, whatever its voicing.
 */
private fun isPlayingOf(chroma: DoubleArray, rms: Double, quietRms: Double, classes: List<Int>): Boolean {
    if (rms < quietRms || matchOf(chroma, classes) < MIN_MATCH) return false
    val root = chroma[classes.first()]
    val strongest = chroma.max()
    return root * root >= strongest * strongest * ROOT_SHARE
}

/**
 * The feedback on each event of [track], the track of a study a take was sung to, from what [analyzer] read of the
 * take: one for each event, `null` where it was missed or is not [isScored]. A frame of the take falls
 * [offsetSeconds] after the music's time, the notes raised [capo] semitones to sound, at [secondsPerTick].
 *
 * The sung pitch is aligned to the notes by dynamic time warping, so a phrase sung early or late still meets its
 * notes. A note's onset is moved to the nearest attack when one is close.
 */
fun notationFeedbackOf(
    track: TrackSource,
    capo: Int,
    analyzer: MusicAnalyzer,
    offsetSeconds: Double,
    secondsPerTick: Double,
): List<NoteFeedback?> {
    val scored = track.events.filter { it.isScored }
    val sung = noteFeedbackOf(scored, capo, analyzer, offsetSeconds, secondsPerTick)
    var next = 0
    return track.events.map { if (it.isScored) sung[next++] else null }
}

/** A point of the pitch sung in a take: the [key] it sounded at [tick], in the notation's keys, as loud as [rms]. */
data class SungPitch(
    val tick: Double,
    val key: Double,
    val rms: Double,
)

/**
 * The pitch [analyzer] read of a take sung to [track], each frame [offsetSeconds] after the music's time and raised
 * [capo] semitones to sound, folded within half an octave of the note last expected, or on its root when it is a chord
 * the frame plays. Unvoiced frames are left out.
 */
fun pitchTraceOf(
    track: TrackSource,
    analyzer: MusicAnalyzer,
    capo: Int,
    offsetSeconds: Double,
    secondsPerTick: Double,
): List<SungPitch> {
    val keys = track.events.filter { it.isScored }
    if (keys.isEmpty()) return emptyList()
    var cursor = 0
    val chordClasses = keys.map { it.chordClassesOf(capo) }
    val quietRms = quietRmsOf(analyzer)
    return analyzer.frames.mapIndexedNotNull { frameIndex, frame ->
        val tick = (frame.seconds + offsetSeconds) / secondsPerTick
        while (cursor + 1 < keys.size && keys[cursor + 1].tick <= tick) cursor++
        val key = keys[cursor].midi ?: return@mapIndexedNotNull null
        chordClasses[cursor]?.let { classes ->
            val isPlaying = isPlayingOf(analyzer.chromaOf(frameIndex), frame.rms, quietRms, classes)
            return@mapIndexedNotNull if (isPlaying) SungPitch(tick, key.toDouble(), frame.rms) else null
        }
        val semitone = frame.voicedSemitone ?: return@mapIndexedNotNull null
        SungPitch(tick, key + foldCents((semitone - capo - key) * 100) / 100, frame.rms)
    }
}

/** Whether this pitch was sung within [HIT_CENTS] of the key [midi]. */
fun SungPitch.isOnPitchOf(midi: Int) = abs(key - midi) * 100 <= HIT_CENTS

/**
 * The indices of the notes of [track] that [trace] has hit so far, without warping: sung within [HIT_CENTS] of their
 * key, while held, for at least [HIT_SHARE] of that, each point holding [frameTicks].
 */
fun hitIndicesOf(track: TrackSource, trace: List<SungPitch>, frameTicks: Double): Set<Int> {
    val scored = track.events.indices.filter { track.events[it].isScored }
    if (scored.isEmpty()) return emptySet()
    val counts = mutableMapOf<Int, Int>()
    var cursor = 0
    for (point in trace) {
        while (cursor + 1 < scored.size && track.events[scored[cursor + 1]].tick <= point.tick) cursor++
        val index = scored[cursor]
        val note = track.events[index]
        val midi = note.midi ?: continue
        if (point.tick < note.tick || point.tick >= note.tick + note.held.ticks) continue
        if (point.isOnPitchOf(midi)) counts[index] = (counts[index] ?: 0) + 1
    }
    return counts.filter { (index, count) -> count * frameTicks >= track.events[index].held.ticks * HIT_SHARE }.keys
}

/** The feedback on each of [expected], raised [capo] semitones to sound, `null` where it was missed. */
private fun noteFeedbackOf(
    expected: List<NotationEvent>,
    capo: Int,
    analyzer: MusicAnalyzer,
    offsetSeconds: Double,
    secondsPerTick: Double,
): List<NoteFeedback?> {
    val missed = List(expected.size) { null }
    if (expected.isEmpty()) return missed
    val hop = analyzer.hopSeconds
    val firstSeconds = expected.first().tick * secondsPerTick - BAND_SECONDS
    val lastSeconds = expected.maxOf { it.tick + it.beats.ticks } * secondsPerTick + BAND_SECONDS
    val frameIndices = analyzer.frames.indices
        .filter { analyzer.frames[it].seconds + offsetSeconds in firstSeconds..lastSeconds }
    if (frameIndices.isEmpty()) return missed
    val frames = frameIndices.map { analyzer.frames[it] }
    val times = frames.map { it.seconds + offsetSeconds }

    // the semitone sung in each frame, and the note expected at its time, NaN and -1 for none
    val sungSemitones = frames.map { it.voicedSemitone ?: Double.NaN }
    val chordClasses = expected.map { it.chordClassesOf(capo) }
    val chromas = if (chordClasses.any { it != null }) frameIndices.map { analyzer.chromaOf(it) } else emptyList()
    val quietRms = quietRmsOf(analyzer)
    var cursor = 0
    val expectedIndices = times.map { seconds ->
        val tick = seconds / secondsPerTick
        while (cursor < expected.size && expected[cursor].tick + expected[cursor].held.ticks <= tick) cursor++
        if (cursor < expected.size && expected[cursor].tick <= tick) cursor else -1
    }

    val path = warpPathOf(frames.size, (BAND_SECONDS / hop).toInt()) { i, j ->
        val index = expectedIndices[i]
        val classes = chordClasses.getOrNull(index)
        if (classes != null) if (frames[j].rms < quietRms) SILENCE_COST else 1 - matchOf(chromas[j], classes)
        else costOf(expected.getOrNull(index)?.midi?.plus(capo), sungSemitones[j])
    }
    val sungFrames = expected.indices.associateWith { mutableListOf<Int>() }
    path.forEach { (i, j) -> expectedIndices[i].takeIf { it >= 0 }?.let { sungFrames.getValue(it).add(j) } }
    val noteFrameCounts = expectedIndices.filter { it >= 0 }.groupingBy { it }.eachCount()
    val onsets = analyzer.onsets.map { it + offsetSeconds }

    return expected.indices.map { index ->
        val note = expected[index]
        val classes = chordClasses[index]
        val aligned = sungFrames.getValue(index).distinct()
        val voiced = aligned.filter {
            if (classes != null) isPlayingOf(chromas[it], frames[it].rms, quietRms, classes) else !sungSemitones[it].isNaN()
        }.sorted()
        val frameCount = noteFrameCounts[index] ?: 0
        if (voiced.isEmpty() || voiced.size < frameCount * HIT_SHARE) return@map null
        val midi = (note.midi ?: return@map null) + capo

        val voicedStart = times[voiced.first()]
        val start = onsets.minByOrNull { abs(it - voicedStart) }?.takeIf { abs(it - voicedStart) <= SNAP_SECONDS }
            ?: voicedStart
        val end = times[voiced.last()] + hop
        val trim = (voiced.size * TRIM_SHARE).toInt()
        val cents = if (classes != null) null else voiced.map { sungSemitones[it] }.sorted()
            .let { it.subList(trim, it.size - trim) }
            .let { pitches -> foldCents((pitches[pitches.size / 2] - midi) * 100) }
        NoteFeedback(
            time = ((start - note.tick * secondsPerTick) / secondsPerTick).roundToInt(),
            pitch = cents,
            ticks = ((end - start) / secondsPerTick).roundToInt(),
        )
    }
}

/**
 * The cheapest path through a [size] by [size] grid, kept within [band] of its diagonal, from its first cell to its
 * last, each step moving one along either side or both, by the cost [costOf] gives each cell and a toll on each step
 * along one side alone.
 */
private fun warpPathOf(size: Int, band: Int, costOf: (Int, Int) -> Double): List<Pair<Int, Int>> {
    val width = 2 * band + 1
    val totals = DoubleArray(size * width) { Double.POSITIVE_INFINITY }
    fun totalOf(i: Int, j: Int) =
        if (i < 0 || j < 0 || j >= size || abs(j - i) > band) Double.POSITIVE_INFINITY else totals[i * width + j - i + band]

    for (i in 0 until size) {
        for (j in maxOf(0, i - band)..minOf(size - 1, i + band)) {
            val before = if (i == 0 && j == 0) 0.0 else
                minOf(totalOf(i - 1, j - 1), totalOf(i - 1, j) + STEP_COST, totalOf(i, j - 1) + STEP_COST)
            totals[i * width + j - i + band] = costOf(i, j) + before
        }
    }

    val path = mutableListOf(size - 1 to size - 1)
    var i = size - 1
    var j = size - 1
    while (i > 0 || j > 0) {
        val diagonal = totalOf(i - 1, j - 1)
        val up = totalOf(i - 1, j) + STEP_COST
        val left = totalOf(i, j - 1) + STEP_COST
        when {
            diagonal <= up && diagonal <= left -> { i--; j-- }
            up <= left -> i--
            else -> j--
        }
        path.add(i to j)
    }
    return path.asReversed()
}

/** The cost of singing [sung], a semitone or NaN for silence, where [expected] is the note's MIDI or `null` for a rest. */
private fun costOf(expected: Int?, sung: Double): Double = when {
    expected == null -> if (sung.isNaN()) 0.0 else REST_COST
    sung.isNaN() -> SILENCE_COST
    else -> minOf(abs(foldCents((sung - expected) * 100)) / 100, MAX_SEMITONES) / MAX_SEMITONES
}

/** The semitone of this frame, or `null` when it is too faint or unsteady to be sung. */
internal val PitchFrame.voicedSemitone
    get() = hertz?.takeIf { confidence >= MIN_CONFIDENCE && rms >= MIN_RMS }?.let(::semitoneOf)

/** The semitone of [hertz] on the MIDI scale. */
private fun semitoneOf(hertz: Double) = 69 + 12 * log2(hertz / 440)

/** [cents] folded within half an octave either way. */
private fun foldCents(cents: Double) = ((cents + 600).mod(1200.0)) - 600

/** How far a phrase may stray from the beat and still meet its notes, the most of a take read ahead of its first. */
const val BAND_SECONDS = 1.0
// what a step off the diagonal costs, so the path bends only where it meets the notes better
private const val STEP_COST = 0.2
private const val SNAP_SECONDS = 0.06
internal const val MIN_CONFIDENCE = 0.8
internal const val MIN_RMS = 0.01
// the share of a frame's energy on a chord's tones to play it
private const val MIN_MATCH = 0.4
// a chord's frame quieter than this share of the take playing out is silence, at any volume
private const val QUIET_SHARE = 0.2
// the least energy of a played chord's root, as a share of its strongest pitch class
private const val ROOT_SHARE = 0.25
private const val HIT_CENTS = 50
// the share of a note heard to count it, live and at the wrap; early in its length, so the feedback keeps up
private const val HIT_SHARE = 0.1
private const val TRIM_SHARE = 0.15
private const val REST_COST = 0.5
private const val SILENCE_COST = 1.0
private const val MAX_SEMITONES = 3.0
