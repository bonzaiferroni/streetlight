package streetlight.web.model

import streetlight.model.music.Drum
import streetlight.model.music.DrumHit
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
     * Sounds [midis] together for [seconds] from [startClock] on the audio clock, or briefly from now, cutting off
     * what this last sounded.
     */
    fun playNotes(midis: List<Int>, startClock: Double? = null, seconds: Double = NOTE_SECONDS) {
        val context = audio.startContext()
        noteBus?.disconnect()
        val bus = context.createGain().also { it.connect(context.destination) }
        noteBus = bus
        val level = ToneSynth.VOICE_LEVEL / sqrt(midis.size.toDouble())
        val notes = midis.map { SynthNote(SynthInstrument.Voice, it) }
        notes.forEach { synth.prepareNote(context, it) }
        val start = startClock ?: context.currentTime
        notes.forEach { synth.voice(context, bus, it, start, seconds, level) }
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
