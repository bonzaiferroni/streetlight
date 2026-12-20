package streetlight.web.model

import kampfire.model.Messenger
import kampfire.model.MutableTap
import kampfire.model.Tap
import kampfire.model.combine
import kampfire.model.mutableTapOf
import kampfire.model.storeOf
import kampfire.utils.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first

/**
 * Records from the microphone and plays back the latest recording, the model of an `audioMic`.
 *
 * Its owner gives [capture], which makes a recording through [audio] and returns the wave to keep, or `null` to keep
 * none, and decides what else becomes of it. Stopping a recording cancels [capture]. Another sound the owner plays on
 * [player] comes after [stop]. Problems go to [messenger].
 */
class AudioMic(
    private val scope: CoroutineScope,
    private val audio: StudioAudio,
    private val player: MusicPlayer,
    private val messenger: Messenger,
    private val capture: suspend () -> Wave?,
) {
    private val state = storeOf(AudioMicState())
    private var job: Job? = null

    /** The latest recording, or `null` before one. The owner may set one made earlier. */
    val waveState: MutableTap<Wave?> = state.mutableTapOf({ it.wave }) { copy(wave = it) }

    /** What this mic is doing. A recording made elsewhere leaves it idle. */
    val phaseState: Tap<AudioMicPhase> = state.combine(audio.recorder.isRecordingState, readValue = ::phaseOf)

    /** Makes a recording, unless the microphone is in use. */
    fun record() {
        if (state.now.isCapturing || audio.recorder.isRecordingState.now || audio.isCalibratingState.now) return
        stop()
        job = scope.launch("AudioMic > record", messenger = messenger) {
            state.set { copy(isCapturing = true) }
            try {
                capture()?.let { waveState.set(it) }
            } finally {
                state.set { copy(isCapturing = false) }
            }
        }
    }

    /** Plays the latest recording from [fromSeconds] into it. */
    fun play(fromSeconds: Double = 0.0) {
        val wave = state.now.wave ?: return
        if (state.now.isCapturing) return
        stop()
        player.play(MusicPlan(emptyList(), listOf(0 to MusicWave(wave, 0.0)), SECONDS_PER_TICK), fromSeconds)
        state.set { copy(isPlaying = true) }
        job = scope.launch("AudioMic > play") {
            player.isPlayingState.flow.first { !it }
            state.set { copy(isPlaying = false) }
        }
    }

    /** Stops the recording or playback under way. */
    fun stop() {
        job?.cancel()
        player.stop()
        state.set { copy(isPlaying = false) }
    }

    /** The peaks of the recording this mic is making, or `null` while it makes none. */
    fun livePeaks() = if (state.now.isCapturing) audio.recorder.livePeaks else null

    /** Where playback stands in the recording in seconds, or `null` while it is not playing. */
    fun playheadSeconds() = if (state.now.isPlaying) player.readSeconds().coerceAtLeast(0.0) else null
}

/** The state of an [AudioMic]: its latest [wave], whether a capture runs, and whether the wave plays. */
private data class AudioMicState(
    val wave: Wave? = null,
    val isCapturing: Boolean = false,
    val isPlaying: Boolean = false,
)

/** What an [AudioMic] is doing. It is [Busy] while the microphone opens, and while a recording is made ready. */
enum class AudioMicPhase { Idle, Busy, Recording, Playing }

/** The [AudioMicPhase] of a mic at [state], while the microphone [isRecording] for it or another. */
private fun phaseOf(state: AudioMicState, isRecording: Boolean) = when {
    state.isCapturing -> if (isRecording) AudioMicPhase.Recording else AudioMicPhase.Busy
    state.isPlaying -> AudioMicPhase.Playing
    else -> AudioMicPhase.Idle
}

/** The tick of a plan that plays a wave alone, which has no tempo: a millisecond. */
private const val SECONDS_PER_TICK = 0.001
