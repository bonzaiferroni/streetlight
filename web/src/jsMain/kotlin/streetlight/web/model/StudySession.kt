package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.Tap
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.MusicStudy
import streetlight.model.music.soundingKeyOf
import streetlight.model.music.trackOf
import streetlight.model.music.ui.NoteEvent
import streetlight.model.music.ui.musicSourceOf
import streetlight.model.music.ui.soundingIndicesOf
import web.animations.awaitAnimationFrame
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

class StudySession(
    scope: CoroutineScope,
    initialStudy: MusicStudy,
    private val player: MusicPlayer,
    private val waveShelf: WaveShelf,
    private val clipLibrary: ClipLibrary,
    private val config: MusicConfig,
    private val audio: StudioAudio,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val sheet = initialStudy.sheet
    private val study = initialStudy.study
    private val label = initialStudy.label
    private val state = storeOf(StudySessionState())
    private val soundingStore = storeOf(emptyList<Int>())
    private val playheadStore = storeOf<Double?>(null)
    /** The music the study sings, its track alone. */
    val source = sheet.musicSourceOf(study.notationId, study.trackId)
    /** The takes saved in the clip library, oldest first. */
    val clipIdsState = state.tapOf { it.clipIds }
    /** The take recorded last, held in memory and saved by none, until the next take replaces it. */
    val liveClipIdState = state.tapOf { it.liveClipId }
    /** The pitch sung in the take recording, or the latest one, cleared as each take starts. */
    val traceState = state.tapOf { it.trace }
    /** The take whose feedback the trace is scored by, `null` while recording or before the first. */
    val traceClipIdState = state.tapOf { it.traceClipId }
    /** The indices of the study track's notes the take recording, or the latest one, hit as it was sung. */
    val hitsState = state.tapOf { it.hits }
    /** The indices of the study track's events sounding as it plays, none while it is still. */
    val soundingState: Tap<List<Int>> = soundingStore
    /** The tick the player has reached, `null` while it is still. */
    val playheadState: Tap<Double?> = playheadStore
    val clips: Map<ClipId, Clip>
        field = mutableMapOf<ClipId, Clip>()
    val waves: Map<ClipId, Wave>
        field = mutableMapOf<ClipId, Wave>()
    val feedbacks: Map<ClipId, List<NoteFeedback?>>
        field = mutableMapOf<ClipId, List<NoteFeedback?>>()

    init {
        // the takes saved in past sessions of this study, their audio read when first played
        this.scope.launch {
            val saved = clipLibrary.readClipsOf(study.trackId, study.notationId)
            saved.forEach { clips[it.clipId] = it }
            state.update { it.copy(clipIds = saved.map { clip -> clip.clipId } + it.clipIds) }
        }
    }

    val secondsPerTick get() = sheet.music.secondsPerTick
    /** The seconds from the first downbeat back to the start of the pickup, negative. */
    val startSeconds get() = source.measureTickOf(0) * secondsPerTick
    /** The seconds from the first downbeat to the end. */
    val endSeconds get() = source.duration * secondsPerTick
    val isCalibratedState = audio.isCalibratedState
    val isCalibratingState = audio.isCalibratingState
    val isRecordingState = audio.recorder.isRecordingState

    fun play() {
        scope.cancelAndLaunch("playback") {
            val musicWaves = waveShelf.musicWavesOf(sheet)
            val plan = source.musicPlanOf(listOf(study.trackId), musicWaves) ?: return@cancelAndLaunch
            player.play(plan.copy(layers = plan.layers + leadLayers()))
            followPlayback()
        }
    }

    /**
     * Records a new take over the lead-in and the click, kept in [clips] and [waves] as the live take once it reaches
     * the end, in place of the last. One stopped early is discarded.
     */
    fun record() {
        scope.cancelAndLaunch("playback", messenger) {
            try {
                capture()
            } finally {
                audio.recorder.cancel()
            }
        }
    }

    /** Plays the clip [clipId] from the start of its lead. */
    fun playClip(clipId: ClipId) {
        val clip = clips[clipId] ?: return
        scope.cancelAndLaunch("playback") {
            val wave = readWave(clipId) ?: return@cancelAndLaunch
            player.play(MusicPlan(emptyList(), listOf(0 to MusicWave(wave, clip.leadSeconds)), sheet.music.secondsPerTick))
            followPlayback()
        }
    }

    /** The audio of the take [clipId], read from the clip library the first time, or `null` when none is stored. */
    suspend fun readWave(clipId: ClipId) = waves[clipId] ?: clipLibrary.readWave(clipId)?.also { waves[clipId] = it }

    /** The feedback on the take [clipId], read again from its audio the first time, or `null` when none is stored. */
    suspend fun readFeedback(clipId: ClipId): List<NoteFeedback?>? {
        feedbacks[clipId]?.let { return it }
        val clip = clips[clipId] ?: return null
        val wave = readWave(clipId) ?: return null
        val analyzer = MusicAnalyzer(wave.sampleRate)
        analyzer.add(wave.channels.toTypedArray())
        return feedbackOf(analyzer, -clip.leadSeconds)?.also { feedbacks[clipId] = it }
    }

    /** Drops the take [clipId], from the clip library too unless it is the live take. */
    fun removeClip(clipId: ClipId) {
        val isLive = state.now.liveClipId == clipId
        dropClip(clipId)
        state.update { it.copy(clipIds = it.clipIds - clipId) }
        if (!isLive) scope.launch(messenger = messenger) { clipLibrary.removeClip(clipId) }
    }

    /** Forgets the take [clipId], and the trace scored by it. */
    private fun dropClip(clipId: ClipId) {
        clips.remove(clipId)
        waves.remove(clipId)
        feedbacks.remove(clipId)
        state.update {
            val isTraced = it.traceClipId == clipId
            it.copy(
                liveClipId = it.liveClipId.takeIf { live -> live != clipId },
                trace = if (isTraced) emptyList() else it.trace,
                traceClipId = if (isTraced) null else it.traceClipId,
                hits = if (isTraced) emptySet() else it.hits,
            )
        }
    }

    fun stop() {
        scope.cancelAndLaunch("playback") { player.stop() }
    }

    /** Measures the setup's latency, so the timing of a take is read against the beat it was sung to. */
    fun calibrate() {
        scope.cancelAndLaunch("playback") {
            player.stop()
            val outcome = audio.calibrate() ?: return@cancelAndLaunch
            outcome.toDataOr(messenger) { return@cancelAndLaunch }
            messenger.deliverSuccess("Calibrated")
        }
    }

    private suspend fun capture() {
        val music = sheet.music
        val track = sheet.trackOf(study.trackId)
        val bars = barsOf(music, track, study.notationId) ?: return
        val analyzer = MusicAnalyzer(audio.startContext().sampleRate.toInt())
        state.update { it.copy(trace = emptyList(), traceClipId = null, hits = emptySet()) }
        audio.recorder.start(analyzer)
        // play once the mic is open, so the lead-in is captured in full
        // td: remove once the analyzer is trusted; the study's own tones give a take that matches the notation
        val studyPlan = source.musicPlanOf(listOf(study.trackId), emptyMap())
        player.play(MusicPlan(leadLayers() + studyPlan?.layers.orEmpty(), emptyList(), music.secondsPerTick))
        val downbeat = audio.clockSeconds - player.readSeconds()
        val latency = audio.latencySecondsState.now ?: 0.0
        // the last notes arrive a round trip after the study ends
        val end = downbeat + source.duration * music.secondsPerTick + latency + TAIL_SECONDS
        try {
            // td: diagnostic, how often the trace grows and how far its points step
            var logSeconds = audio.clockSeconds
            var updates = 0
            var loggedSize = 0
            var lastSize = 0
            while (audio.clockSeconds < end) {
                markSounding()
                audio.recorder.liveStartClock?.let { startClock -> traceOf(analyzer, startClock - latency - downbeat) }
                    ?.let { trace -> state.update { it.copy(trace = trace, hits = hitsOf(trace, analyzer)) } }
                val trace = state.now.trace
                if (trace.size != lastSize) updates++
                // td: diagnostic, each new point far from its note, and whether it opens a run after a gap
                val frameTicks = analyzer.hopSeconds / secondsPerTick
                val scored = source.tracks.firstOrNull()?.events?.filterIsInstance<NoteEvent>()?.filter { it.midi != null }.orEmpty()
                for (index in lastSize until trace.size) {
                    val point = trace[index]
                    val expected = scored.lastOrNull { it.tick <= point.tick }?.midi ?: continue
                    if (abs(point.key - expected) < 4) continue
                    val isFresh = index == 0 || point.tick - trace[index - 1].tick > frameTicks * 1.5
                    console.log("td: far point ${(point.key * 100).roundToInt() / 100.0} for $expected at tick ${point.tick.roundToInt()}, fresh $isFresh, rms ${(point.rms * 1000).roundToInt()}e-3")
                }
                lastSize = trace.size
                if (audio.clockSeconds - logSeconds >= 1.0) {
                    val steps = trace.takeLast(50).zipWithNext { a, b -> abs(b.key - a.key) * 100 }
                    val step = if (steps.isEmpty()) 0 else steps.average().roundToInt()
                    console.log("td: trace +${trace.size - loggedSize} points in $updates updates, mean step $step cents")
                    logSeconds = audio.clockSeconds
                    updates = 0
                    loggedSize = trace.size
                }
                awaitAnimationFrame()
            }
        } finally {
            soundingStore.set(emptyList())
            playheadStore.set(null)
        }

        val captured = audio.recorder.stop() ?: return
        val feedback = feedbackOf(analyzer, captured.startClock - latency - downbeat)
        // kept from as far ahead of the pickup as scoring reads, so the stored take scores again the same
        val untrimmedLead = downbeat - captured.startClock + latency
        val sampleRate = captured.pcm.sampleRate
        val trimFrames = ((untrimmedLead + startSeconds - BAND_SECONDS) * sampleRate).toInt().coerceAtLeast(0)
        val wave = captured.pcm.trimmedFrom(trimFrames)
        val clip = Clip(
            clipId = ClipId.random(),
            name = "$label · Take ${state.now.clipIds.size + 1}",
            bpm = music.bpm,
            time = music.time,
            soundingKey = music.soundingKeyOf(track),
            bars = bars,
            leadSeconds = untrimmedLead - trimFrames.toDouble() / sampleRate,
            trackId = study.trackId,
            notationId = study.notationId,
            timing = feedback?.let { timingDriftOf(source.tracks.first(), it) },
            pitch = feedback?.let { pitchDriftOf(it) },
        )
        state.now.liveClipId?.let { dropClip(it) }
        clips[clip.clipId] = clip
        waves[clip.clipId] = wave
        feedback?.let { feedbacks[clip.clipId] = it }
        state.update {
            it.copy(
                liveClipId = clip.clipId,
                trace = traceOf(analyzer, captured.startClock - latency - downbeat) ?: it.trace,
                traceClipId = clip.clipId,
            )
        }
    }

    /** The feedback on the study track from what [analyzer] read of a take, its frames [offsetSeconds] after the music. */
    private fun feedbackOf(analyzer: MusicAnalyzer, offsetSeconds: Double) = source.tracks.firstOrNull()?.let {
        notationFeedbackOf(it, capo, analyzer, offsetSeconds, secondsPerTick)
    }

    /** The pitch [analyzer] has read of a take so far, its frames [offsetSeconds] after the music. */
    private fun traceOf(analyzer: MusicAnalyzer, offsetSeconds: Double) = source.tracks.firstOrNull()?.let {
        pitchTraceOf(it, analyzer.frames, capo, offsetSeconds, secondsPerTick)
    }

    /** The notes of the study track [trace] has hit, each of its points a frame of [analyzer]. */
    private fun hitsOf(trace: List<SungPitch>, analyzer: MusicAnalyzer) = source.tracks.firstOrNull()
        ?.let { hitIndicesOf(it, trace, analyzer.hopSeconds / secondsPerTick) }.orEmpty()

    /** The semitones the study track is raised to sound. */
    private val capo get() = (sheet.music.capo ?: 0) + (sheet.trackOf(study.trackId).capo ?: 0)

    /** Marks the events sounding each frame until playback ends. */
    private suspend fun followPlayback() {
        try {
            while (player.isPlayingState.now) {
                markSounding()
                awaitAnimationFrame()
            }
        } finally {
            soundingStore.set(emptyList())
            playheadStore.set(null)
        }
    }

    /** Marks the player's place, and the events sounding there. */
    private fun markSounding() {
        val playhead = player.readSeconds() / secondsPerTick
        playheadStore.set(playhead)
        soundingStore.set(source.tracks.firstOrNull()?.soundingIndicesOf(floor(playhead).toInt()).orEmpty())
    }

    /** The guide note and the drummer that lead in the study, with the click while it is on. */
    private fun leadLayers(): List<ToneLayer> {
        val time = sheet.music.time
        val guide = source.firstToneOf(study.trackId)?.midi?.let { guideLayerOf(time, it) }
        return listOfNotNull(guide) + drummerLayerOf(time, source.duration, config.isClickOnState.now)
    }
}

data class StudySessionState(
    val clipIds: List<ClipId> = emptyList(),
    val liveClipId: ClipId? = null,
    val trace: List<SungPitch> = emptyList(),
    val traceClipId: ClipId? = null,
    val hits: Set<Int> = emptySet(),
)

private const val TAIL_SECONDS = 0.1

