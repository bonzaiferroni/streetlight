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
import streetlight.model.music.ui.musicSourceOf
import streetlight.model.music.ui.soundingIndicesOf
import web.animations.awaitAnimationFrame
import kotlin.math.floor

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
    /** The music the study sings, its track alone. */
    val source = sheet.musicSourceOf(study.notationId, study.trackId)
    val clipIdsState = state.tapOf { it.clipIds }
    /** The indices of the study track's events sounding as it plays, none while it is still. */
    val soundingState: Tap<List<Int>> = soundingStore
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
    val isCalibratedState = audio.isCalibratedState
    val isCalibratingState = audio.isCalibratingState

    fun play() {
        scope.cancelAndLaunch("playback") {
            val musicWaves = waveShelf.musicWavesOf(sheet)
            val plan = source.musicPlanOf(listOf(study.trackId), musicWaves) ?: return@cancelAndLaunch
            player.play(plan.copy(layers = plan.layers + leadLayers()))
            followPlayback()
        }
    }

    /**
     * Records a new clip over the lead-in and the click, kept in [clips] and [waves] once it reaches the end. One
     * stopped early is discarded.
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

    /** Drops the take [clipId], from the clip library too. */
    fun removeClip(clipId: ClipId) {
        clips.remove(clipId)
        waves.remove(clipId)
        feedbacks.remove(clipId)
        state.update { it.copy(clipIds = it.clipIds - clipId) }
        scope.launch(messenger = messenger) { clipLibrary.removeClip(clipId) }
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
            while (audio.clockSeconds < end) {
                markSounding()
                awaitAnimationFrame()
            }
        } finally {
            soundingStore.set(emptyList())
        }

        val captured = audio.recorder.stop() ?: return
        val feedback = feedbackOf(analyzer, captured.startClock - latency - downbeat)
        val clip = Clip(
            clipId = ClipId.random(),
            name = "$label · Take ${state.now.clipIds.size + 1}",
            bpm = music.bpm,
            time = music.time,
            soundingKey = music.soundingKeyOf(track),
            bars = bars,
            leadSeconds = downbeat - captured.startClock + latency,
            trackId = study.trackId,
            notationId = study.notationId,
            timing = feedback?.let { timingDriftOf(source.tracks.first(), it) },
            pitch = feedback?.let { pitchDriftOf(it) },
        )
        clipLibrary.saveClip(clip, captured.pcm).toDataOr(messenger) { return }
        clips[clip.clipId] = clip
        waves[clip.clipId] = captured.pcm
        feedback?.let { feedbacks[clip.clipId] = it }
        state.update { it.copy(clipIds = it.clipIds + clip.clipId) }
    }

    /** The feedback on the study track from what [analyzer] read of a take, its frames [offsetSeconds] after the music. */
    private fun feedbackOf(analyzer: MusicAnalyzer, offsetSeconds: Double) = source.tracks.firstOrNull()?.let {
        val capo = (sheet.music.capo ?: 0) + (sheet.trackOf(study.trackId).capo ?: 0)
        notationFeedbackOf(it, capo, analyzer, offsetSeconds, secondsPerTick)
    }

    /** Marks the events sounding each frame until playback ends. */
    private suspend fun followPlayback() {
        try {
            while (player.isPlayingState.now) {
                markSounding()
                awaitAnimationFrame()
            }
        } finally {
            soundingStore.set(emptyList())
        }
    }

    /** Marks the events sounding at the player's place. */
    private fun markSounding() {
        val tick = floor(player.readSeconds() / secondsPerTick).toInt()
        soundingStore.set(source.tracks.firstOrNull()?.soundingIndicesOf(tick).orEmpty())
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
)

private const val TAIL_SECONDS = 0.1

