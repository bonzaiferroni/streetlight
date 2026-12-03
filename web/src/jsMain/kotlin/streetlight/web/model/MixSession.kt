package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.Mix
import streetlight.model.music.MusicSheet
import streetlight.model.music.ui.MixTimeline
import streetlight.model.music.ui.mixTimelineOf
import streetlight.model.music.ui.musicSourceOf
import web.animations.awaitAnimationFrame

/**
 * A recording session of [mix] over [sheet]: a lead-in, each of its captures in turn, then the whole music performed
 * over them, each capture playing again through the pedal as it is recorded. Problems go to [messenger].
 */
class MixSession(
    scope: CoroutineScope,
    private val mix: Mix,
    val sheet: MusicSheet,
    private val player: MusicPlayer,
    private val config: MusicConfig,
    private val audio: StudioAudio,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val playheadStore = storeOf<Double?>(null)
    private val takeStore = storeOf<MusicWave?>(null)
    /** The whole music the mix performs. */
    val source = sheet.musicSourceOf(null, null)
    val timeline: MixTimeline = source.mixTimelineOf(mix, LEAD_MEASURES)
    val secondsPerTick get() = source.secondsPerTick
    val isRecordingState = audio.recorder.isRecordingState
    val isCalibratedState = audio.isCalibratedState
    val isCalibratingState = audio.isCalibratingState
    /** The session tick the recording has reached, `null` while it is still. */
    val playheadState: Tap<Double?> = playheadStore
    /** The stage the recording is in, `null` while it is still. */
    val stageState = playheadStore.tapOf { playhead -> playhead?.let { stageOf(it) } }
    /**
     * The latest session's whole recording, its session tick 0 falling its lead into it, `null` before the first or
     * once one is stopped early.
     */
    val takeState: Tap<MusicWave?> = takeStore

    /** Records a session from its lead-in to the end of its performance, kept in [takeState] once it reaches the end. */
    fun record() {
        if (timeline.captures.isEmpty()) return
        scope.cancelAndLaunch("session", messenger) {
            try {
                capture()
            } finally {
                audio.pedal.stop()
                audio.recorder.cancel()
                playheadStore.set(null)
            }
        }
    }

    fun stop() {
        scope.cancelAndLaunch("session") { player.stop() }
    }

    /** Measures the setup's latency, so each capture lands on the beat it was played to. */
    fun calibrate() {
        scope.cancelAndLaunch("session") {
            player.stop()
            val outcome = audio.calibrate() ?: return@cancelAndLaunch
            outcome.toDataOr(messenger) { return@cancelAndLaunch }
            messenger.deliverSuccess("Calibrated")
        }
    }

    private suspend fun capture() {
        audio.startContext()
        audio.recorder.start()
        val micSource = audio.recorder.liveSource ?: return
        // play once the mic is open, so the lead-in is captured in full
        player.play(MusicPlan(sessionLayers(), emptyList(), secondsPerTick))
        val startClock = audio.clockSeconds - player.readSeconds()
        val latency = audio.latencySecondsState.now ?: 0.0
        audio.pedal.start(micSource, timeline, startClock, secondsPerTick, latency)
        // the last sounds arrive a round trip after the session ends
        val end = startClock + timeline.endTick * secondsPerTick + latency + TAIL_SECONDS
        while (audio.clockSeconds < end) {
            playheadStore.set(player.readSeconds() / secondsPerTick)
            awaitAnimationFrame()
        }
        val captured = audio.recorder.stop() ?: return
        takeStore.set(MusicWave(captured.pcm, startClock - captured.startClock + latency))
    }

    /** The stage of the session at [tick]. */
    private fun stageOf(tick: Double): MixStage {
        if (tick >= timeline.performanceTick - source.pickup.ticks) return MixStage.Performance
        val index = timeline.captures.indexOfLast { tick >= it.windowTick }
        return if (index < 0) MixStage.Lead else MixStage.Capture(index)
    }

    /**
     * The drummer counting in the first capture and clicking through the session while the click is on, the guide note
     * of the first capture, and the tones of each guided capture.
     */
    private fun sessionLayers(): List<ToneLayer> {
        val time = sheet.music.time
        val firstCapture = timeline.captures.first()
        val drummer = drummerLayerOf(time, timeline.endTick - firstCapture.startTick, config.isClickOnState.now)
        val guide = source.firstToneOf(firstCapture.trackId)?.midi?.let { guideLayerOf(time, it) }
        val guidedIds = mix.items.filter { it.isGuided }.map { it.notationId }.toSet()
        val guidedTones = timeline.captures.filter { it.notationId in guidedIds }
            .flatMap { capture ->
                sheet.musicSourceOf(capture.notationId, capture.trackId).musicTonesOf(listOf(capture.trackId))
                    .map { it.shiftedBy(capture.startTick) }
            }
        return (listOfNotNull(drummer, guide).map { it.shiftedBy(firstCapture.startTick) } + guidedTones).filter { it.isNotEmpty }
    }
}

/** A stage of a [MixSession]: the lead-in, the capture of the item at [Capture.index], or the performance. */
sealed interface MixStage {
    data object Lead : MixStage
    data class Capture(val index: Int) : MixStage
    data object Performance : MixStage
}

/** This layer with each tone [ticks] later. */
private fun ToneLayer.shiftedBy(ticks: Int) = ToneLayer(tones.map { tone ->
    when (tone) {
        is NoteTone -> NoteTone(tone.startTick + ticks, tone.ticks, tone.midi, tone.volume)
        is DrumTone -> DrumTone(tone.startTick + ticks, tone.drum, tone.volume)
    }
})

/** The measures of the lead-in, room for the guide note and the drummer's count before the first capture. */
private const val LEAD_MEASURES = 3

private const val TAIL_SECONDS = 0.1
