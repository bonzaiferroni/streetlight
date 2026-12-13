package streetlight.model.music.analysis

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import streetlight.model.music.Key
import streetlight.model.music.text.PitchSnap
import streetlight.model.music.text.snapMidi
import java.io.File
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.test.Test

/**
 * Not a check: runs [listenedNotesOf] on each listener dump in data/ddump and writes its notes beside the dump as
 * kotlin.notes.json, for tools/listenerLab/score.py to score against the lab's port and the scribe's notes.
 */
class ListenedNotesLab {

    @Test
    fun `listened notes of each dump`() {
        val folders = File(DUMPS).listFiles { file -> File(file, "listen.json").exists() }.orEmpty()
        for (folder in folders) {
            val dump = json.decodeFromString<LabDump>(File(folder, "listen.json").readText())
            val notes = listenedNotesOf(
                line = dump.lineOf(),
                onsetSeconds = dump.onsets,
                startSeconds = dump.startSeconds,
                secondsPerTick = dump.secondsPerTick,
                snapTicks = dump.snapTicks,
                snapMidi = { dump.key.snapMidi(it, PitchSnap.valueOf(dump.pitchSnap)) },
            )
            val written = notes.map { LabNote(it.tick, it.beats.ticks, it.midi) }
            File(folder, "kotlin.notes.json").writeText(json.encodeToString(written))
            println("${folder.name}: ${notes.size} notes")
        }
    }
}

/** The line the listener reads from the frames of this dump, through the gates it was recorded with. */
private fun LabDump.lineOf(): MelodyLine {
    val quiet = maxOf(minRms, quietRms)
    val midis = frames.map { frame ->
        val hertz = frame.hertz?.takeIf { frame.confidence >= minConfidence && frame.rms >= quiet }
        val midi = hertz?.let { 69 + 12 * log2(it / 440) }
        midi?.takeIf { it.roundToInt() in rangeLow..rangeHigh } ?: Double.NaN
    }
    val hop = frames[1].seconds - frames[0].seconds
    return MelodyLine(midis.toDoubleArray(), FrameTimeline(hop, frames[0].seconds))
}

@Serializable
private class LabDump(
    val key: Key,
    val secondsPerTick: Double,
    val startSeconds: Double,
    val quietRms: Double,
    val minConfidence: Double,
    val minRms: Double,
    val rangeLow: Int,
    val rangeHigh: Int,
    val pitchSnap: String,
    val snapTicks: Int,
    val frames: List<LabFrame>,
    val onsets: List<Double>,
)

@Serializable
private class LabFrame(val seconds: Double, val hertz: Double?, val confidence: Double, val rms: Double)

@Serializable
private class LabNote(val tick: Int, val ticks: Int, val midi: Int)

private val json = Json { ignoreUnknownKeys = true }
private const val DUMPS = "../data/ddump"
