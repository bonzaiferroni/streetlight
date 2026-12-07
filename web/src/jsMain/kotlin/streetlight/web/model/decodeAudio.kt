package streetlight.web.model

import js.buffer.ArrayBuffer
import js.typedarrays.toUint8Array
import web.audio.AudioContext
import web.audio.decodeAudioData

/**
 * The PCM of the audio file [bytes], in any format the browser reads, such as Ogg Opus, M4A, MP3 or WAV, at the sample
 * rate of [context], or `null` when it cannot be decoded.
 */
suspend fun decodeAudio(context: AudioContext, bytes: ByteArray): Wave? = try {
    val buffer = context.decodeAudioData(bytes.toUint8Array().buffer.unsafeCast<ArrayBuffer>())
    val channels = List(buffer.numberOfChannels) { buffer.getChannelData(it).unsafeCast<FloatArray>() }
    Wave(buffer.sampleRate.toInt(), channels)
} catch (error: Throwable) {
    null
}
