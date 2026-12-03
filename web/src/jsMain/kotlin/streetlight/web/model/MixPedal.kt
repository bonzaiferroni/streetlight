package streetlight.web.model

import streetlight.model.music.ui.MixTimeline
import web.audio.AudioContext
import web.audio.AudioNode
import web.audio.AudioWorkletNode
import web.audio.AudioWorkletProcessorName
import web.blob.Blob
import web.blob.BlobPropertyBag
import web.url.URL
import web.worklets.addModule
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Plays each capture of a mix again as it is recorded, from a buffer as long as the session on the context
 * [startContext] starts: what the mic hears in a capture is written to every place it plays again, ahead of the
 * playback reading it.
 */
class MixPedal(
    private val startContext: () -> AudioContext,
) {
    private var node: AudioWorkletNode? = null
    private var source: AudioNode? = null
    private var isModuleLoaded = false

    /**
     * Starts the session of [timeline], its tick 0 at [startClock] on the context's clock and each tick [secondsPerTick]
     * long, hearing [source], which hears a sound [latencySeconds] after it is made. Any session already running is
     * stopped first.
     */
    suspend fun start(source: AudioNode, timeline: MixTimeline, startClock: Double, secondsPerTick: Double, latencySeconds: Double) {
        stop()
        val context = startContext()
        loadModule(context)
        val sampleRate = context.sampleRate.toDouble()
        fun frameOf(tick: Int) = (tick * secondsPerTick * sampleRate).roundToInt()
        // each capture as its window's first frame and the frame after it, then each frame it plays again from
        val captures = timeline.captures.map { capture ->
            intArrayOf(frameOf(capture.windowTick), frameOf(capture.startTick + capture.ticks)) +
                capture.playTicks.map { frameOf(it - capture.pickupTicks) }
        }.toTypedArray()
        val session = arrayOf(
            (startClock * sampleRate).roundToInt(),
            (latencySeconds * sampleRate).roundToInt(),
            ceil(timeline.endTick * secondsPerTick * sampleRate).toInt(),
            captures,
        )
        val pedal = AudioWorkletNode(context, AudioWorkletProcessorName(PEDAL_PROCESSOR))
        pedal.port.postMessage(session)
        source.connect(pedal)
        pedal.connect(context.destination)
        node = pedal
        this.source = source
    }

    /** Stops the session, silencing what it plays. */
    fun stop() {
        val pedal = node ?: return
        node = null
        source?.disconnect(pedal)
        source = null
        pedal.port.postMessage(STOP_MESSAGE)
        pedal.disconnect()
        pedal.port.close()
    }

    private suspend fun loadModule(context: AudioContext) {
        if (isModuleLoaded) return
        val moduleUrl = URL.createObjectURL(Blob(arrayOf(PEDAL_PROCESSOR_SOURCE), BlobPropertyBag(type = "text/javascript")))
        try {
            context.audioWorklet.addModule(moduleUrl)
        } finally {
            URL.revokeObjectURL(moduleUrl)
        }
        isModuleLoaded = true
    }
}

private const val PEDAL_PROCESSOR = "mix-pedal"
private const val STOP_MESSAGE = "stop"

// the session arrives as [startFrame, latencyFrames, lengthFrames, captures], each capture
// [windowStart, windowEnd, ...playStarts] in frames of the session; captures that play together add up
// language=JS
private const val PEDAL_PROCESSOR_SOURCE = """
class MixPedalProcessor extends AudioWorkletProcessor {
    constructor() {
        super();
        this.buffer = null;
        this.stopped = false;
        this.port.onmessage = (event) => {
            if (event.data === "$STOP_MESSAGE") {
                this.stopped = true;
                return;
            }
            const [startFrame, latencyFrames, lengthFrames, captures] = event.data;
            this.startFrame = startFrame;
            this.latencyFrames = latencyFrames;
            this.captures = captures;
            this.buffer = new Float32Array(lengthFrames);
        };
    }

    process(inputs, outputs) {
        if (this.stopped) return false;
        if (this.buffer === null) return true;
        const input = inputs[0];
        const mic = input.length > 0 ? input[0] : null;
        const output = outputs[0];
        const length = this.buffer.length;
        for (let i = 0; i < output[0].length; i++) {
            const at = currentFrame + i - this.startFrame;
            if (mic !== null) {
                // what the mic hears now was made a latency ago
                const heard = at - this.latencyFrames;
                for (const capture of this.captures) {
                    if (heard < capture[0] || heard >= capture[1]) continue;
                    const offset = heard - capture[0];
                    for (let p = 2; p < capture.length; p++) {
                        const to = capture[p] + offset;
                        if (to < length) this.buffer[to] += mic[i];
                    }
                }
            }
            const sample = at >= 0 && at < length ? this.buffer[at] : 0;
            for (const channel of output) channel[i] = sample;
        }
        return true;
    }
}
registerProcessor("$PEDAL_PROCESSOR", MixPedalProcessor);
"""
