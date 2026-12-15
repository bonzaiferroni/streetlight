package streetlight.web.model

import streetlight.model.music.Drum
import streetlight.model.music.sound.RingingSound
import streetlight.model.music.sound.ToneSound
import web.audio.AudioNode
import web.audio.AudioScheduledSourceNode
import web.audio.BaseAudioContext
import kotlin.math.pow

/** The synthesized notes and drums of the studio, sounded into any context, live or offline. */
class ToneSynth {
    private val kit = DrumKit()
    private val cache = SynthCache()

    /** Whether [note] sounds without first being rendered. */
    fun isReady(note: SynthNote) = note.instrument.sound !is RingingSound || cache.isRendered(note)

    /** Renders [note] with [context], when it is not ready to sound. */
    fun prepareNote(context: BaseAudioContext, note: SynthNote) {
        val sound = note.instrument.sound as? RingingSound ?: return
        cache.readOrRenderNote(context, note, sound)
    }

    /**
     * Sounds [note] into [bus] from [start] for [duration] seconds at [level], joined [offset] seconds after it was
     * struck. Returns the sources.
     */
    fun voice(
        context: BaseAudioContext,
        bus: AudioNode,
        note: SynthNote,
        start: Double,
        duration: Double,
        level: Double,
        offset: Double = 0.0,
    ): List<AudioScheduledSourceNode> = when (val sound = note.instrument.sound) {
        is RingingSound -> ring(context, bus, note, sound, start, duration, level, offset)
        ToneSound -> hold(context, bus, note.midi, start, duration, level)
    }

    /** Sounds [note] as [sound], ringing on its own until it is let go after [duration]. */
    private fun ring(
        context: BaseAudioContext,
        bus: AudioNode,
        note: SynthNote,
        sound: RingingSound,
        start: Double,
        duration: Double,
        level: Double,
        offset: Double,
    ): List<AudioScheduledSourceNode> {
        val buffer = cache.readOrRenderNote(context, note, sound)
        if (offset >= buffer.duration) return emptyList()

        val gain = context.createGain()
        val ringLevel = (level * RING_GAIN).toFloat()
        if (offset > 0) {
            // a note joined partway fades in, since its wave is cut where it may not be at rest
            gain.gain.setValueAtTime(0f, start)
            gain.gain.linearRampToValueAtTime(ringLevel, start + JOIN_SECONDS)
        } else {
            gain.gain.setValueAtTime(ringLevel, start)
        }
        val end = start + duration
        gain.gain.setTargetAtTime(0f, end, (sound.releaseSeconds / 3).toFloat())
        gain.connect(bus)

        val source = context.createBufferSource()
        source.buffer = buffer
        source.connect(gain)
        source.start(start, offset)
        source.stop(end + sound.releaseSeconds * 2)
        return listOf(source)
    }

    /**
     * Sounds [midi] into [bus] from [start] for [duration] seconds at [level]: its first harmonics under one envelope
     * that blooms, relaxes into a softer sustain, and releases just before the note ends. Returns the oscillators.
     */
    private fun hold(
        context: BaseAudioContext,
        bus: AudioNode,
        midi: Int,
        start: Double,
        duration: Double,
        level: Double,
    ): List<AudioScheduledSourceNode> {
        val envelope = context.createGain()
        envelope.gain.setValueAtTime(0f, start)
        envelope.gain.linearRampToValueAtTime(level.toFloat(), start + ATTACK_SECONDS)
        envelope.gain.setTargetAtTime((level * SUSTAIN_RATIO).toFloat(), start + SETTLE_SECONDS, SETTLE_TIME_CONSTANT)
        envelope.gain.setTargetAtTime(0f, start + duration * RELEASE_POINT, RELEASE_TIME_CONSTANT)
        envelope.connect(bus)

        val frequency = 440.0 * 2.0.pow((midi - 69) / 12.0)
        return HARMONICS.map { (multiple, amplitude) ->
            val oscillator = context.createOscillator()
            oscillator.frequency.value = (frequency * multiple).toFloat()
            val gain = context.createGain()
            gain.gain.value = amplitude.toFloat()
            oscillator.connect(gain)
            gain.connect(envelope)
            oscillator.start(start)
            // the release tail outlasts the note, so the oscillators run on until it has faded
            oscillator.stop(start + duration + TAIL_SECONDS)
            oscillator
        }
    }

    /** Strikes [drum] at [volume], from 0 to 1, into [bus] at [start]. Returns the sources. */
    fun strike(context: BaseAudioContext, bus: AudioNode, drum: Drum, volume: Double, start: Double) =
        kit.strike(context, bus, drum, volume, start)

    companion object {
        /** The gain of a voice at full volume. */
        const val VOICE_LEVEL = 0.18
    }
}

/** The gain that brings a ringing note up to the loudness of a held tone. */
private const val RING_GAIN = 1 / 0.35
private const val JOIN_SECONDS = 0.005

/** The multiple of the fundamental and the relative level of each harmonic a voice sounds. */
private val HARMONICS = listOf(1 to 1.0, 2 to 0.3, 3 to 0.12)

private const val ATTACK_SECONDS = 0.03
private const val SETTLE_SECONDS = 0.05
private const val SETTLE_TIME_CONSTANT = 0.2f
private const val SUSTAIN_RATIO = 0.65

/** The point in a note, as a share of its length, where its release begins. */
private const val RELEASE_POINT = 0.92
private const val RELEASE_TIME_CONSTANT = 0.05f
private const val TAIL_SECONDS = 0.3
