@file:OptIn(ExperimentalWasmJsInterop::class)

package streetlight.web.model

import js.buffer.ArrayBuffer
import js.typedarrays.Float32Array
import kampfire.model.Tap
import kampfire.model.storeOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import streetlight.model.music.StrumStroke
import web.audio.AudioNode
import web.audio.BaseAudioContext
import web.audio.OfflineAudioContext
import web.audio.startRendering
import web.audio.AudioScheduledSourceNode
import web.audio.GainNode
import web.events.EventHandler
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/** Plays a [MusicPlan] through the speakers on [audio], its tones sounded by [synth], rendering notes ahead in [scope]. */
class MusicPlayer(
    private val scope: CoroutineScope,
    private val audio: StudioAudio,
    private val synth: ToneSynth,
) {
    private val sources = mutableListOf<AudioScheduledSourceNode>()
    private var bus: GainNode? = null
    private var startClock = 0.0

    // renders and schedules the notes not ready when playback began
    private var renderJob: Job? = null

    private val playingStore = storeOf(false)
    val isPlayingState: Tap<Boolean> = playingStore

    /**
     * Plays [plan] from [fromSeconds] after its first downbeat, before it for a pickup to sound, or from its first sound
     * when it is `null`. Any playback already running is stopped first.
     */
    fun play(plan: MusicPlan, fromSeconds: Double? = null) {
        stop()
        val context = audio.startContext()
        val runBus = context.createGain().also { it.connect(context.destination) }
        bus = runBus
        val startTick = fromSeconds?.let { (it / plan.secondsPerTick).toInt() } ?: plan.firstTick

        // render the first notes before reading the clock, so they start on time
        val leadTick = startTick + (RENDER_LEAD_SECONDS / plan.secondsPerTick).toInt()
        val tones = plan.tonesFrom(startTick)
        tones.takeWhile { it.startTick < leadTick }.flatMap { it.toSynthNotes() }.forEach { synth.prepareNote(context, it) }
        val (readyTones, laterTones) = tones.partition { tone -> tone.toSynthNotes().all { synth.isReady(it) } }

        val runClock = context.currentTime + START_DELAY_SECONDS - startTick * plan.secondsPerTick
        startClock = runClock
        scheduleWaves(context, runBus, plan, startTick, runClock, ::keep)
        readyTones.forEach { scheduleTone(context, runBus, plan, it, startTick, runClock, ::keep) }
        if (laterTones.isNotEmpty()) renderJob = scope.launch {
            laterTones.forEach { tone ->
                tone.toSynthNotes().filterNot { synth.isReady(it) }.forEach { note ->
                    // let the page draw between notes
                    delay(1)
                    synth.prepareNote(context, note)
                }
                scheduleTone(context, runBus, plan, tone, startTick, runClock, ::keep)
            }
            renderJob = null
            endWhenSilent()
        }
        playingStore.set(sources.isNotEmpty() || renderJob != null)
    }

    /** Renders [plan] from its first sound to the end of its last into mono PCM at [RENDER_RATE]. */
    suspend fun render(plan: MusicPlan): Wave {
        val startClock = -plan.firstTick * plan.secondsPerTick
        val seconds = plan.endClockOf(startClock) + RENDER_TAIL_SECONDS
        val context = OfflineAudioContext(1, ceil(seconds * RENDER_RATE).toInt(), RENDER_RATE.toFloat())
        scheduleWaves(context, context.destination, plan, plan.firstTick, startClock) { }
        plan.tonesFrom(plan.firstTick).forEach { tone ->
            scheduleTone(context, context.destination, plan, tone, plan.firstTick, startClock) { }
        }
        val buffer = context.startRendering()
        return Wave(RENDER_RATE, listOf(buffer.getChannelData(0).unsafeCast<FloatArray>()))
    }

    /**
     * Schedules the waves of [plan] into [bus] of [context] from [startTick], tick 0 falling at [startClock], handing each
     * source it starts to [keep].
     */
    private fun scheduleWaves(
        context: BaseAudioContext,
        bus: AudioNode,
        plan: MusicPlan,
        startTick: Int,
        startClock: Double,
        keep: (AudioScheduledSourceNode) -> Unit,
    ) {
        val secondsPerTick = plan.secondsPerTick
        val playClock = startClock + startTick * secondsPerTick
        plan.waveStarts.forEach { (tick, musicWave) ->
            val at = startClock + tick * secondsPerTick - musicWave.leadSeconds
            // a wave already under way where playback begins plays what is left of it
            val offset = max(playClock - at, 0.0)
            if (offset < musicWave.wave.durationSeconds) keep(waveSource(context, bus, musicWave.wave, at + offset, offset))
        }
    }

    /**
     * Schedules [tone] of [plan] into [bus] of [context], in a playback from [startTick] with tick 0 falling at
     * [startClock], handing each source it starts to [keep].
     */
    private fun scheduleTone(
        context: BaseAudioContext,
        bus: AudioNode,
        plan: MusicPlan,
        tone: Tone,
        startTick: Int,
        startClock: Double,
        keep: (AudioScheduledSourceNode) -> Unit,
    ) {
        val toneClock = startClock + tone.startTick * plan.secondsPerTick
        when (tone) {
            is DrumTone -> synth.strike(context, bus, tone.drum, tone.volume, toneClock).forEach(keep)
            is NoteTone -> {
                val playClock = startClock + startTick * plan.secondsPerTick
                val voiceLevel = ToneSynth.VOICE_LEVEL * tone.volume / sqrt(tone.midi.size.toDouble())
                tone.toSynthNotes().forEachIndexed { index, note ->
                    val noteClock = toneClock + index * tone.instrument.strumSeconds
                    val noteTicks = tone.noteTicks[tone.midi.indexOf(note.midi)]
                    val endClock = toneClock + noteTicks * plan.secondsPerTick
                    // a note already sounding where playback begins, or rendered too late, sounds what is left of it
                    val start = maxOf(noteClock, playClock, context.currentTime)
                    if (start >= endClock) return@forEachIndexed
                    synth.voice(context, bus, note, start, endClock - start, voiceLevel, start - noteClock).forEach(keep)
                }
            }
        }
    }

    /** The seconds from the first downbeat the latest playback has reached, below 0 before it. */
    fun readSeconds() = audio.clockSeconds - startClock

    /** Plays [plan], or stops what is playing instead. */
    fun toggle(plan: MusicPlan?) {
        if (isPlayingState.now) stop() else plan?.let { play(it) }
    }

    /** Stops every tone playing, silencing their release tails at once. */
    fun stop() {
        renderJob?.cancel()
        renderJob = null
        bus?.disconnect()
        bus = null
        val current = sources.toList()
        sources.clear()
        current.forEach { source ->
            source.onended = null
            source.stop()
        }
        playingStore.set(false)
    }

    /** Plays [wave] into [bus] from [start] on the audio clock, [offset] seconds into it. */
    private fun waveSource(
        context: BaseAudioContext,
        bus: AudioNode,
        wave: Wave,
        start: Double,
        offset: Double,
    ): AudioScheduledSourceNode {
        val buffer = context.createBuffer(wave.channels.size, wave.frameCount, wave.sampleRate.toFloat())
        wave.channels.forEachIndexed { index, samples ->
            buffer.copyToChannel(samples.unsafeCast<Float32Array<ArrayBuffer>>(), index)
        }
        val source = context.createBufferSource()
        source.buffer = buffer
        source.connect(bus)
        source.start(start, offset)
        return source
    }

    /** Keeps [source] until it ends, so playback is known to run while any source does. */
    private fun keep(source: AudioScheduledSourceNode) {
        source.onended = EventHandler { endSource(source) }
        sources.add(source)
    }

    private fun endSource(source: AudioScheduledSourceNode) {
        sources.remove(source)
        endWhenSilent()
    }

    /** Ends playback once nothing sounds and no note is left to render. */
    private fun endWhenSilent() {
        if (sources.isEmpty() && renderJob == null) playingStore.set(false)
    }
}

/** The tones of this plan that sound in a playback from [tick], in the order they start. */
private fun MusicPlan.tonesFrom(tick: Int) = layers.flatMap { it.tones }
    .filter { if (it is NoteTone) it.endTick > tick else it.startTick >= tick }
    .sortedBy { it.startTick }

/** The notes this tone sounds, in the order its stroke crosses them, none for a drum. */
private fun Tone.toSynthNotes() = when (this) {
    is NoteTone -> (if (stroke == StrumStroke.Up) midi.sortedDescending() else midi.sorted())
        .map { SynthNote(instrument, it, strike) }
    is DrumTone -> emptyList()
}

private const val START_DELAY_SECONDS = 0.1

/** How far into a playback notes are rendered before it starts. */
private const val RENDER_LEAD_SECONDS = 1.5
private const val RENDER_RATE = 48_000
private const val RENDER_TAIL_SECONDS = 1.0
