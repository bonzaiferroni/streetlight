package streetlight.model.io

import kampfire.api.ApiTransport
import kampfire.api.getApi
import kampfire.api.postApi
import kampfire.model.Outcome
import streetlight.model.Api
import streetlight.model.music.MusicId
import streetlight.model.music.MusicShareContent

/** The calls of `Api.Musics`. */
class MusicClient(private val transport: ApiTransport) {
    /** The music [musicId] as it is shared, or `null` when it is not. */
    suspend fun readShare(musicId: MusicId): Outcome<MusicShareContent?> = transport.getApi(Api.Musics.Read, musicId)

    /** Shares [content], or syncs it when it is already shared, returning it as the server holds it. */
    suspend fun share(content: MusicShareContent): Outcome<MusicShareContent> = transport.postApi(Api.Musics.Share, content)
}
