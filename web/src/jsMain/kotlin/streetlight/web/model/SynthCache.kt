@file:OptIn(ExperimentalWasmJsInterop::class)

package streetlight.web.model

import js.buffer.ArrayBuffer
import js.typedarrays.Float32Array
import streetlight.model.music.sound.SynthInstrument
import streetlight.model.music.sound.RingingSound
import streetlight.model.music.sound.renderNote
import web.audio.AudioBuffer
import web.audio.BaseAudioContext
import kotlin.math.abs

/** A note of [midi] played by [instrument], struck at [strike] from 0 to 1. */
data class SynthNote(
    val instrument: SynthInstrument,
    val midi: Int,
    val strike: Double = MODERATE_STRIKE,
)

/** The notes rendered so far, each rendered once and kept until many others have been played since. */
class SynthCache {
    // in the order they were last played
    private val buffers = linkedMapOf<SynthNote, AudioBuffer>()

    /** Whether [note] is rendered. */
    fun isRendered(note: SynthNote) = note in buffers

    /** The samples of [note] ringing as [sound], for any context, made by [context] when they are not rendered yet. */
    fun readOrRenderNote(context: BaseAudioContext, note: SynthNote, sound: RingingSound): AudioBuffer {
        val buffer = buffers.remove(note) ?: renderBuffer(context, note, sound)
        buffers[note] = buffer
        if (buffers.size > MAX_NOTES) buffers.remove(buffers.keys.first())
        return buffer
    }

    private fun renderBuffer(context: BaseAudioContext, note: SynthNote, sound: RingingSound): AudioBuffer {
        val rendered = sound.renderNote(note.midi, note.strike, RING_SECONDS, RENDER_RATE)
        val end = rendered.indexOfLast { abs(it) > SILENCE } + 1
        val samples = rendered.copyOf(end.coerceAtLeast(1))
        val buffer = context.createBuffer(1, samples.size, RENDER_RATE.toFloat())
        buffer.copyToChannel(samples.unsafeCast<Float32Array<ArrayBuffer>>(), 0)
        return buffer
    }
}

/** The strike of a note played neither softly nor loudly. */
private const val MODERATE_STRIKE = 0.6

private const val RENDER_RATE = 48_000

/** The longest a note rings. */
private const val RING_SECONDS = 8.0

/** The level a note's end is cut below. */
private const val SILENCE = 0.0005f
private const val MAX_NOTES = 128
