package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapIn
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import streetlight.model.music.ui.MusicTarget
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.Mix
import streetlight.model.music.MusicSheet
import streetlight.model.music.soundingKey
import streetlight.model.studio.MixDao
import streetlight.model.music.ui.MixTimeline
import streetlight.model.music.ui.mixTimelineOf
import streetlight.model.music.ui.musicSourceOf
import web.animations.awaitAnimationFrame
import kotlin.time.Clock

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
    private val clipLibrary: ClipLibrary,
    private val mixDao: MixDao,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val playheadStore = storeOf<Double?>(null)
    private val clipIdStore = storeOf(mix.clipId)
    /** The audio of the latest take, read from the clip library the first time it is played when it predates the session. */
    private var clipWave: MusicWave? = null
    /** The whole music the mix performs. */
    val source = sheet.musicSourceOf(MusicTarget())
    val timeline: MixTimeline = source.mixTimelineOf(mix, LEAD_MEASURES)
    val secondsPerTick get() = source.secondsPerTick
    val isRecordingState = audio.recorder.isRecordingState
    val isCalibratedState = audio.isCalibratedState
    val isCalibratingState = audio.isCalibratingState
    /** The session tick the recording has reached, `null` while it is still. */
    val playheadState: Tap<Double?> = playheadStore
    /** The stage the recording is in, `null` while it is still. */
    val stageState = playheadStore.tapOf { playhead -> playhead?.let { stageOf(it) } }
    /** The clip the mix's latest take is kept as, `null` before the first. */
    val clipIdState: Tap<ClipId?> = clipIdStore
    /** The clips saved of the mix, newest first, its latest take aside. */
    val clipsState = clipLibrary.flowClipsOf(mix.mixId)
        .combine(clipIdStore.flow) { clips, latestId -> clips.filter { it.clipId != latestId }.sortedByDescending { it.recordedAt } }
        .tapIn(scope, emptyList())

    /**
     * Records a session from its lead-in to the end of its performance, rendered and kept as the mix's latest take once
     * it reaches the end, overwriting the last. One stopped early is discarded.
     */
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
        val wave = renderWave(MusicWave(captured.pcm, startClock - captured.startClock + latency))
        val clip = Clip(
            clipId = clipIdStore.now ?: ClipId.random(),
            bpm = sheet.music.bpm,
            meter = sheet.music.meter,
            soundingKey = sheet.music.soundingKey,
            bars = source.measureCount,
            leadSeconds = wave.leadSeconds,
            recordedAt = Clock.System.now(),
            musicId = sheet.music.musicId,
            mixId = mix.mixId,
        )
        clipWave = wave
        // apart from the session, so recording again straight after cannot cut the save short
        scope.launch(messenger = messenger) { saveMixClip(clip, wave.wave) }
    }

    /**
     * The mix of [wave], a session's whole recording with its session tick 0 its lead into it: the recording, with each
     * capture added wherever it plays again, from the first capture when the mix keeps its capture stage, else from the
     * performance's pickup, its lead the seconds to the performance's first downbeat.
     */
    suspend fun renderWave(wave: MusicWave): MusicWave {
        val captureStarts = timeline.captures.flatMap { capture ->
            val from = wave.leadSeconds + capture.windowTick * secondsPerTick
            val to = wave.leadSeconds + (capture.startTick + capture.ticks) * secondsPerTick
            val slice = MusicWave(wave.wave.slicedOf(from, to), capture.pickupTicks * secondsPerTick)
            capture.playTicks.map { it to slice }
        }
        val plan = MusicPlan(emptyList(), listOf(0 to wave) + captureStarts, secondsPerTick)
        val rendered = player.render(plan)
        val cropTick = if (mix.isCaptured) timeline.captures.first().windowTick else timeline.performanceTick - source.pickup.ticks
        // the render starts at the plan's first tick, the start of the recording
        val cropSeconds = (cropTick - plan.firstTick) * secondsPerTick
        return MusicWave(rendered.trimmedFrom((cropSeconds * rendered.sampleRate).toInt()), (timeline.performanceTick - cropTick) * secondsPerTick)
    }

    /** Plays the mix's latest take. */
    fun playWave() {
        scope.cancelAndLaunch("session") {
            val wave = readClipWave() ?: return@cancelAndLaunch
            player.play(MusicPlan(emptyList(), listOf(0 to wave), secondsPerTick))
        }
    }

    /** Plays the saved clip [clipId]. */
    fun playClip(clipId: ClipId) {
        scope.cancelAndLaunch("session") {
            val wave = readMusicWave(clipId) ?: return@cancelAndLaunch
            player.play(MusicPlan(emptyList(), listOf(0 to wave), secondsPerTick))
        }
    }

    /** Removes the saved clip [clipId] from the clip library. */
    fun removeClip(clipId: ClipId) {
        scope.launch(messenger = messenger) { clipLibrary.removeClip(clipId) }
    }

    /** Saves a copy of the mix's latest take to the clip library. */
    fun saveWave() {
        val clipId = clipIdStore.now ?: return
        scope.launch(messenger = messenger) {
            val clip = clipLibrary.readClip(clipId)?.copy(clipId = ClipId.random()) ?: return@launch
            val wave = readClipWave() ?: return@launch
            clipLibrary.saveClip(clip, wave.wave).toDataOr(messenger) { return@launch }
            messenger.deliverSuccess("Saved")
        }
    }

    /** The audio of the latest take, or `null` before the first. */
    private suspend fun readClipWave(): MusicWave? {
        clipWave?.let { return it }
        val clipId = clipIdStore.now ?: return null
        return readMusicWave(clipId)?.also { clipWave = it }
    }

    /** The audio of the clip [clipId] with its lead, or `null` when none is stored. */
    private suspend fun readMusicWave(clipId: ClipId): MusicWave? {
        val clip = clipLibrary.readClip(clipId) ?: return null
        val wave = clipLibrary.readWave(clipId) ?: return null
        return MusicWave(wave, clip.leadSeconds)
    }

    /** Stores [clip] as the mix's latest take, in place of the last, and binds the mix to it after the first. */
    private suspend fun saveMixClip(clip: Clip, wave: Wave) {
        clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return }
        if (clipIdStore.now == clip.clipId) return
        clipIdStore.set(clip.clipId)
        val current = mixDao.flowMix(mix.mixId).first() ?: mix
        mixDao.saveMix(current.copy(clipId = clip.clipId))
    }

    /** The stage of the session at [tick]. */
    private fun stageOf(tick: Double): MixStage {
        if (tick >= timeline.performanceTick - source.pickup.ticks) return MixStage.Performance
        val index = timeline.captures.indexOfLast { tick >= it.windowTick }
        return if (index < 0) MixStage.Lead else MixStage.Capture(index)
    }

    /**
     * The drummer counting in the first capture and clicking while the click is on until a capture keeps time, the guide note
     * of the first capture, and the tones of each guided capture.
     */
    private fun sessionLayers(): List<ToneLayer> {
        val meter = sheet.music.meter
        val firstCapture = timeline.captures.first()
        val drummer = drummerLayerOf(meter, timeline.clickEndTick - firstCapture.startTick, config.isClickOnState.now)
        val guide = source.firstToneOf(firstCapture.trackId)?.midi?.let { guideLayerOf(meter, it) }
        val guidedIds = mix.items.filter { it.isGuided }.map { it.notationId }.toSet()
        val guidedTones = timeline.captures.filter { it.notationId in guidedIds }
            .flatMap { capture ->
                sheet.musicSourceOf(MusicTarget(trackId = capture.trackId, notationId = capture.notationId)).musicTonesOf(listOf(capture.trackId))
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
        is NoteTone -> NoteTone(
            tone.startTick + ticks, tone.ticks, tone.midi, tone.instrument, tone.strike, tone.volume, tone.stroke,
            tone.noteTicks,
        )
        is DrumTone -> DrumTone(tone.startTick + ticks, tone.drum, tone.volume)
    }
})

/** The measures of the lead-in, room for the guide note and the drummer's count before the first capture. */
private const val LEAD_MEASURES = 3

private const val TAIL_SECONDS = 0.1
