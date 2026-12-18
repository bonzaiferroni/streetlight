package streetlight.web.model

import js.typedarrays.Int8Array
import js.typedarrays.toByteArray
import js.typedarrays.toUint8Array
import kampfire.model.Ok
import kampfire.model.Outcome
import kampfire.model.Tap
import kampfire.model.toDataOr
import kampfire.model.storeOf
import kotlinx.coroutines.flow.first
import streetlight.model.music.Clip
import streetlight.model.music.ClipId
import streetlight.model.music.MixId
import streetlight.model.music.NotationId
import streetlight.model.music.TrackId
import streetlight.model.studio.StudioDb
import web.blob.arrayBuffer
import web.fs.FileSystemDirectoryHandle
import web.fs.FileSystemGetDirectoryOptions
import web.fs.FileSystemGetFileOptions
import web.fs.createWritable
import web.fs.getDirectoryHandle
import web.fs.getFile
import web.fs.getFileHandle
import web.fs.removeEntry
import web.fs.write
import web.navigator.navigator
import web.storage.getDirectory
import web.storage.persist
import web.streams.close

/**
 * The clips a user plays, kept on the device whether or not they have an account: each [Clip] in [db], and its
 * audio as a mono Ogg Opus file in the browser's private file system, decoded at the sample rate of [audio]. A shared
 * clip's [Clip.url] is its public home.
 */
class ClipLibrary(
    private val audio: StudioAudio,
    private val db: StudioDb,
) {
    private var directory: FileSystemDirectoryHandle? = null

    private val persistedStore = storeOf<Boolean?>(null)

    /** Whether the browser keeps the clips when space runs low, or `null` before the first clip is stored. */
    val isPersistedState: Tap<Boolean?> = persistedStore

    suspend fun readClip(clipId: ClipId) = db.clip.flowClip(clipId).first()
    suspend fun readClips() = db.clip.flowClips().first()
    suspend fun readClipsOf(trackId: TrackId, notationId: NotationId?) = db.clip.readClipsOf(trackId, notationId)
    fun flowClipsOf(mixId: MixId) = db.clip.flowClipsOf(mixId)

    /** Encodes [pcm] and stores it as the audio of [clip], in place of any clip of its id, or gives the problem. */
    suspend fun saveClip(clip: Clip, pcm: Wave): Outcome<Unit> {
        val bytes = encodeOggOpus(pcm).toDataOr { return it }
        if (persistedStore.now == null) persistedStore.set(navigator.storage.persist())
        val handle = readDirectory().getFileHandle(clip.clipId.fileName, FileSystemGetFileOptions(create = true))
        val stream = handle.createWritable()
        stream.write(bytes.toUint8Array())
        stream.close()
        db.clip.saveClip(clip)
        return Ok(Unit)
    }

    /** The audio of the clip [clipId], or `null` when none is stored or its file cannot be read. */
    suspend fun readWave(clipId: ClipId): Wave? {
        val bytes = readBytes(clipId) ?: return null
        return decodeAudio(audio.context, bytes)
    }

    /** The stored Ogg Opus file of the clip [clipId], or `null` when none is stored. */
    suspend fun readBytes(clipId: ClipId): ByteArray? {
        val handle = readFileHandle(clipId.fileName) ?: return null
        return Int8Array(handle.getFile().arrayBuffer()).toByteArray()
    }

    /** Removes the clip [clipId], its binding to music as a reference, and its audio, if stored. */
    suspend fun removeClip(clipId: ClipId) {
        db.clip.removeClip(clipId)
        db.listenClip.removeListenClip(clipId)
        if (readFileHandle(clipId.fileName) == null) return
        readDirectory().removeEntry(clipId.fileName)
    }

    private suspend fun readFileHandle(name: String) = try {
        readDirectory().getFileHandle(name)
    } catch (error: Throwable) {
        if (error.asDynamic().name != NOT_FOUND) throw error
        null
    }

    private suspend fun readDirectory() = directory
        ?: navigator.storage.getDirectory().getDirectoryHandle(CLIP_DIRECTORY, FileSystemGetDirectoryOptions(create = true))
            .also { directory = it }
}

/** The name of the file holding the clip. */
private val ClipId.fileName get() = "$value.opus"

private const val CLIP_DIRECTORY = "clips"
private const val NOT_FOUND = "NotFoundError"
