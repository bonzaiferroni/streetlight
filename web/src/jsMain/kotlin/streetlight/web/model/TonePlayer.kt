package streetlight.web.model

import streetlight.model.music.Drum
import streetlight.model.music.DrumHit
import streetlight.model.music.sound.RingingSound
import streetlight.model.music.sound.SynthInstrument
import web.audio.AudioScheduledSourceNode
import web.audio.GainNode
import kotlin.math.sqrt

/** Plays notes and clicks live on [audio], sounded by [synth], over any other playback. */
class TonePlayer(
    private val audio: StudioAudio,
    private val synth: ToneSynth,
) {
    private var noteBus: GainNode? = null
    private val clicks = mutableListOf<AudioScheduledSourceNode>()

    /**
     * Sounds [midis] together on [instrument] for [seconds] from [startClock] on the audio clock, or briefly from now,
     * fading out what this last sounded.
     */
    fun playNotes(
        midis: List<Int>,
        instrument: SynthInstrument,
        startClock: Double? = null,
        seconds: Double = if (instrument.sound is RingingSound) RING_SECONDS else NOTE_SECONDS,
    ) {
        val context = audio.startContext()
        val notes = midis.sorted().map { SynthNote(instrument, it) }
        notes.forEach { synth.prepareNote(context, it) }

        noteBus?.gain?.setTargetAtTime(0f, context.currentTime, FADE_TIME_CONSTANT)
        val bus = context.createGain().also { it.connect(context.destination) }
        noteBus = bus

        val level = ToneSynth.VOICE_LEVEL / sqrt(midis.size.toDouble())
        val start = startClock ?: context.currentTime
        notes.forEachIndexed { index, note ->
            synth.voice(context, bus, note, start + index * instrument.strumSeconds, seconds, level)
        }
    }

    /** Clicks sticks at [startClock] on the audio clock, louder for an [accent]. */
    fun click(startClock: Double, accent: Boolean) {
        val context = audio.startContext()
        clicks.addAll(synth.strike(context, context.destination, Drum.Sticks, (if (accent) DrumHit.Accent else DrumHit.Normal).volume, startClock))
    }

    /** Silences every note and click this sounded or has yet to sound. */
    fun stop() {
        noteBus?.disconnect()
        noteBus = null
        clicks.forEach { it.stop() }
        clicks.clear()
    }
}

private const val NOTE_SECONDS = 0.35

/** How long a brief note is held on an instrument that rings. */
private const val RING_SECONDS = 1.0
private const val FADE_TIME_CONSTANT = 0.01f
