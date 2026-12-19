package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.ModelScope
import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.storeOf
import kampfire.model.tapOf
import kampfire.model.toDataOr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import streetlight.model.music.ui.MusicTarget
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.MusicStudy
import streetlight.model.music.Drift
import streetlight.model.music.Progress
import streetlight.model.music.ProgressPoint
import streetlight.model.music.soundingKeyOf
import streetlight.model.music.trackOf
import streetlight.model.music.ui.musicSourceOf
import streetlight.model.music.ui.soundingIndicesOf
import streetlight.model.studio.ProgressDao
import streetlight.model.studio.StudyDao
import web.animations.awaitAnimationFrame
import kotlin.math.floor
import kotlin.time.Clock

class StudySession(
    scope: CoroutineScope,
    initialStudy: MusicStudy,
    initialClips: List<Clip>,
    private val player: MusicPlayer,
    private val waveShelf: WaveShelf,
    private val clipLibrary: ClipLibrary,
    private val progressDao: ProgressDao,
    private val studyDao: StudyDao,
    private val config: MusicConfig,
    private val audio: StudioAudio,
    private val messenger: Messenger,
) {
    private val scope = ModelScope(scope, this::class)
    private val sheet = initialStudy.sheet
    private val study = initialStudy.study
    private val label = initialStudy.label
    /** The clip the study's latest take is kept as, overwritten by each new take, `null` before the first. */
    private var studyClipId = study.clipId
    private val state = storeOf(StudySessionState())
    private val soundingStore = storeOf(emptyList<Int>())
    private val playheadStore = storeOf<Double?>(null)
    private val progressStore = storeOf<Progress?>(null)
    /** The music the study sings, its track alone. */
    val source = sheet.musicSourceOf(MusicTarget(trackId = study.trackId, notationId = study.notationId))
    /** The takes saved in the clip library, oldest first. */
    val clipIdsState = state.tapOf { it.clipIds }
    /** The study's latest take, kept in the clip library apart from the saved takes until the next overwrites it. */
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
    /** The study's scored takes, `null` until read. */
    val progressState: Tap<Progress?> = progressStore
    /** The drift of the study's recent takes on average, `null` before the first. */
    val recentDriftState = progressStore.tapOf { it?.recentDrift }
    val clips: Map<ClipId, Clip>
        field = mutableMapOf<ClipId, Clip>()
    val waves: Map<ClipId, Wave>
        field = mutableMapOf<ClipId, Wave>()
    val feedbacks: Map<ClipId, List<NoteFeedback?>>
        field = mutableMapOf<ClipId, List<NoteFeedback?>>()

    init {
        // the takes of past sessions of this study, their audio read when first played
        initialClips.forEach { clips[it.clipId] = it }
        state.set(StudySessionState(
            clipIds = initialClips.map { it.clipId }.filter { it != study.clipId },
            liveClipId = study.clipId?.takeIf { it in clips },
        ))
        // td: consider initial state provision
        this.scope.launch {
            progressStore.set(progressDao.readProgress(study.trackId, study.notationId) ?: Progress(study.trackId, study.notationId))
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

    /** The study on a timeline from the start of its pickup, scrolled by playback and locked while it plays or records. */
    val timeline = Timeline(
        endSecondsState = storeOf<Double?>(endSeconds - startSeconds),
        player = player,
        isLockedState = isRecordingState.combine(player.isPlayingState) { isRecording, isPlaying -> isRecording || isPlaying },
        initialSpanSeconds = WINDOW_MEASURES * source.meter.measure.ticks * secondsPerTick,
    )

    fun play() {
        scope.cancelAndLaunch("playback") {
            val musicWaves = waveShelf.musicWavesOf(sheet)
            val plan = source.musicPlanOf(listOf(study.trackId), musicWaves) ?: return@cancelAndLaunch
            player.play(plan.copy(layers = plan.layers + leadLayers()))
            followPlayback()
        }
    }

    /**
     * Records a new take over the lead-in and the click, kept as the study's latest take once it reaches the end,
     * overwriting the last, and scored in [progressState] once the setup is calibrated, if its track can be.
     * One stopped early is discarded.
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

    /** The feedback on the take [clipId], read again from its audio the first time, or `null` when none is stored or it is not scored. */
    suspend fun readFeedback(clipId: ClipId): List<NoteFeedback?>? {
        feedbacks[clipId]?.let { return it }
        val clip = clips[clipId] ?: return null
        val wave = readWave(clipId) ?: return null
        val analyzer = MusicAnalyzer(wave.sampleRate)
        analyzer.add(wave.channels.toTypedArray())
        return feedbackOf(analyzer, -clip.leadSeconds)?.also { feedbacks[clipId] = it }
    }

    /** Drops the take [clipId], from the clip library too. */
    fun removeClip(clipId: ClipId) {
        dropClip(clipId)
        state.update { it.copy(clipIds = it.clipIds - clipId) }
        scope.launch(messenger = messenger) { clipLibrary.removeClip(clipId) }
    }

    /** Saves a copy of the latest take to the clip library, where it joins the saved takes. */
    fun saveLiveClip() {
        val liveId = state.now.liveClipId ?: return
        val clip = clips[liveId]?.copy(clipId = ClipId.random(), label = "$label · Take ${state.now.clipIds.size + 1}") ?: return
        scope.launch(messenger = messenger) {
            val wave = readWave(liveId) ?: return@launch
            clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return@launch }
            clips[clip.clipId] = clip
            waves[clip.clipId] = wave
            feedbacks[liveId]?.let { feedbacks[clip.clipId] = it }
            state.update { it.copy(clipIds = it.clipIds + clip.clipId) }
        }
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
        audio.recorder.start(analyzer::add)
        // play once the mic is open, so the lead-in is captured in full
        // td: remove once the analyzer is trusted; the study's own tones give a take that matches the notation
        val studyPlan = source.musicPlanOf(listOf(study.trackId), emptyMap())
        player.play(MusicPlan(leadLayers() + studyPlan?.layers.orEmpty(), emptyList(), music.secondsPerTick))
        val downbeat = audio.clockSeconds - player.readSeconds()
        val latency = audio.latencySecondsState.now ?: 0.0
        // the last notes arrive a round trip after the study ends
        val end = downbeat + source.duration * music.secondsPerTick + latency + TAIL_SECONDS
        try {
            while (audio.clockSeconds < end) {
                markSounding()
                audio.recorder.liveStartClock?.let { startClock -> traceOf(analyzer, startClock - latency - downbeat) }
                    ?.let { trace -> state.update { it.copy(trace = trace, hits = hitsOf(trace, analyzer)) } }
                awaitAnimationFrame()
            }
        } finally {
            soundingStore.set(emptyList())
            playheadStore.set(null)
        }

        val captured = audio.recorder.stop() ?: return
        val feedback = feedbackOf(analyzer, captured.startClock - latency - downbeat)
        val drift = feedback?.let { notes -> scoredTrack?.let { driftOf(it, notes, music.meter.pulse) } }
        // kept from as far ahead of the pickup as scoring reads, so the stored take scores again the same
        val untrimmedLead = downbeat - captured.startClock + latency
        val sampleRate = captured.pcm.sampleRate
        val trimFrames = ((untrimmedLead + startSeconds - BAND_SECONDS) * sampleRate).toInt().coerceAtLeast(0)
        val wave = captured.pcm.trimmedFrom(trimFrames)
        val clip = Clip(
            clipId = studyClipId ?: ClipId.random(),
            label = "$label Study",
            bpm = music.bpm,
            meter = music.meter,
            soundingKey = music.soundingKeyOf(track),
            bars = bars,
            leadSeconds = untrimmedLead - trimFrames.toDouble() / sampleRate,
            trackId = study.trackId,
            notationId = study.notationId,
            drift = drift,
        )
        state.now.liveClipId?.let { dropClip(it) }
        clips[clip.clipId] = clip
        waves[clip.clipId] = wave
        feedback?.let { feedbacks[clip.clipId] = it }
        if (audio.isCalibratedState.now) drift?.let { addProgress(it) }
        state.update {
            it.copy(
                liveClipId = clip.clipId,
                trace = traceOf(analyzer, captured.startClock - latency - downbeat) ?: it.trace,
                traceClipId = clip.clipId,
            )
        }
        // apart from playback, so playing again straight after cannot cut the save short
        scope.launch(messenger = messenger) { saveStudyClip(clip, wave) }
    }

    /** Stores [clip] as the study's latest take, in place of the last, and binds the study to it after the first. */
    private suspend fun saveStudyClip(clip: Clip, wave: Wave) {
        clipLibrary.saveClip(clip, wave).toDataOr(messenger) { return }
        if (studyClipId == clip.clipId) return
        studyClipId = clip.clipId
        val current = studyDao.flowStudy(study.trackId, study.notationId).first() ?: study
        studyDao.upsert(current.copy(clipId = clip.clipId))
    }

    /** Adds a take of [drift] to the study's progress, and stores it. */
    private suspend fun addProgress(drift: Drift) {
        val progress = progressStore.now ?: progressDao.readProgress(study.trackId, study.notationId)
            ?: Progress(study.trackId, study.notationId)
        val point = ProgressPoint(Clock.System.now(), drift.pitch, drift.timing, drift.missed)
        val next = progress.copy(metrics = progress.metrics + point)
        progressStore.set(next)
        progressDao.saveProgress(next)
    }

    /** The study track, `null` when takes of it are not scored. */
    private val scoredTrack get() = source.targetTrack?.takeIf { it.isScorable }

    /** The feedback on the study track from what [analyzer] read of a take, its frames [offsetSeconds] after the music. */
    private fun feedbackOf(analyzer: MusicAnalyzer, offsetSeconds: Double) = scoredTrack?.let {
        notationFeedbackOf(it, capo, analyzer, offsetSeconds, secondsPerTick)
    }

    /** The pitch [analyzer] has read of a take so far, its frames [offsetSeconds] after the music. */
    private fun traceOf(analyzer: MusicAnalyzer, offsetSeconds: Double) = scoredTrack?.let {
        pitchTraceOf(it, analyzer, capo, offsetSeconds, secondsPerTick)
    }

    /** The notes of the study track [trace] has hit, each of its points a frame of [analyzer]. */
    private fun hitsOf(trace: List<SungPitch>, analyzer: MusicAnalyzer) = scoredTrack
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
        timeline.scroll(player.readSeconds() - startSeconds)
        soundingStore.set(source.targetTrack?.soundingIndicesOf(floor(playhead).toInt()).orEmpty())
    }

    /** The guide note and the drummer that lead in the study, with the click while it is on. */
    private fun leadLayers(): List<ToneLayer> {
        val meter = sheet.music.meter
        val guide = source.firstToneOf(study.trackId)?.midi?.let { guideLayerOf(meter, it) }
        return listOfNotNull(guide) + drummerLayerOf(meter, source.duration, config.isClickOnState.now)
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

/** The measures the timeline's window opens on. */
private const val WINDOW_MEASURES = 4

