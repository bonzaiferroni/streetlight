package streetlight.web.model

import streetlight.model.music.ui.MusicTarget
import streetlight.model.music.Clip
import streetlight.model.music.MusicSheet
import streetlight.model.music.trackOf
import streetlight.model.music.ui.musicSourceOf

/** Shows the take [clip], sung to the music of [sheet], with its audio read from [clipLibrary]. */
class ClipEditor(
    val clip: Clip,
    private val sheet: MusicSheet,
    private val clipLibrary: ClipLibrary,
) {
    private var wave: Wave? = null
    private var feedback: List<NoteFeedback?>? = null

    /** The music the take was sung to, its track alone. */
    val source = sheet.musicSourceOf(MusicTarget(trackId = clip.trackId, notationId = clip.notationId))

    private val secondsPerTick get() = sheet.music.secondsPerTick
    /** The seconds from the first downbeat back to the start of the pickup, negative. */
    val startSeconds get() = source.measureTickOf(0) * secondsPerTick
    /** The seconds from the first downbeat to the end. */
    val endSeconds get() = source.duration * secondsPerTick

    /** The audio of the take, read from the clip library the first time, or `null` when none is stored. */
    suspend fun readWave() = wave ?: clipLibrary.readWave(clip.clipId)?.also { wave = it }

    /** The feedback on the take, read from its audio the first time, or `null` when none is stored or it is not scored. */
    suspend fun readFeedback(): List<NoteFeedback?>? {
        feedback?.let { return it }
        val track = source.targetTrack?.takeIf { it.isScorable } ?: return null
        val wave = readWave() ?: return null
        val analyzer = MusicAnalyzer(wave.sampleRate)
        analyzer.add(wave.channels.toTypedArray())
        return notationFeedbackOf(track, capo, analyzer, -clip.leadSeconds, secondsPerTick).also { feedback = it }
    }

    /** The semitones the take's track is raised to sound. */
    private val capo get() = (sheet.music.capo ?: 0) + (clip.trackId?.let { sheet.trackOf(it).capo } ?: 0)
}
