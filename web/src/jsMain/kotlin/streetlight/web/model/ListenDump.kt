package streetlight.web.model

import kotlinx.serialization.Serializable
import streetlight.model.music.Key
import streetlight.model.music.TimeSignature
import streetlight.model.music.analysis.ListenedNote
import streetlight.model.music.ui.MusicSource

/** What a recording held and what was read from it, laid out for a debug dump. */
@Serializable
data class ListenDump(
    val bpm: Int,
    val time: TimeSignature,
    val key: Key,
    val secondsPerTick: Double,
    val startClock: Double,
    val captureClock: Double,
    val latencySeconds: Double?,
    val startSeconds: Double,
    val loudRms: Double,
    val quietRms: Double,
    val minConfidence: Double,
    val minRms: Double,
    val rangeLow: Int,
    val rangeHigh: Int,
    val pitchSnap: String,
    val snapTicks: Int,
    val frames: List<DumpFrame>,
    val onsets: List<Double>,
    val notes: List<DumpNote>,
)

/** A [PitchFrame] in a debug dump. */
@Serializable
data class DumpFrame(val seconds: Double, val hertz: Double?, val confidence: Double, val rms: Double)

/** A [ListenedNote] in a debug dump, its start and length in ticks. */
@Serializable
data class DumpNote(val tick: Int, val ticks: Int, val midi: Int)

/**
 * The [ListenDump] of a recording begun at [captureClock] in the music of [source]: what [listening] read from it,
 * the [notes] made of that from [startSeconds] into the recording, whose clock was [startClock], with the
 * [latencySeconds], [quietRms], [range] and the snaps of [config] they were made with.
 */
fun listenDumpOf(
    source: MusicSource,
    listening: MusicAnalyzer,
    notes: List<ListenedNote>,
    startClock: Double,
    captureClock: Double,
    latencySeconds: Double?,
    startSeconds: Double,
    quietRms: Double,
    range: IntRange,
    config: MusicConfig,
) = ListenDump(
    bpm = source.bpm,
    time = source.time,
    key = source.key,
    secondsPerTick = source.secondsPerTick,
    startClock = startClock,
    captureClock = captureClock,
    latencySeconds = latencySeconds,
    startSeconds = startSeconds,
    loudRms = listening.loudRms,
    quietRms = quietRms,
    minConfidence = MIN_CONFIDENCE,
    minRms = MIN_RMS,
    rangeLow = range.first,
    rangeHigh = range.last,
    pitchSnap = config.pitchSnapState.now.name,
    snapTicks = config.timeSnapState.now.beats.ticks,
    frames = listening.frames.map { DumpFrame(it.seconds, it.hertz, it.confidence, it.rms) },
    onsets = listening.onsets,
    notes = notes.map { DumpNote(it.tick, it.beats.ticks, it.midi) },
)
