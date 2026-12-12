package streetlight.web.model

import kampfire.model.Ok
import kampfire.model.Outcome
import kampfire.model.Problem
import kampfire.model.toDataOr
import streetlight.model.music.ui.MusicTarget
import streetlight.web.utility.downloadFile
import streetlight.model.music.MusicSheet
import streetlight.model.music.TrackClip
import streetlight.model.music.ui.musicSourceOf

/**
 * Hands the viewer [sheet] as an Ogg Opus file, rendered by [player] with [musicWaves] in place of tones,
 * or gives the problem. This is the deliberate second encode of any take it holds.
 */
suspend fun exportOgg(player: MusicPlayer, sheet: MusicSheet, musicWaves: Map<TrackClip, MusicWave>): Outcome<Unit> {
    val plan = sheet.musicSourceOf(MusicTarget()).musicPlanOf(sheet.tracks.map { it.trackId }, musicWaves)
        ?: return Problem("The song has nothing to play yet")
    val wave = player.render(plan)
    val bytes = encodeOggOpus(wave).toDataOr { return it }
    downloadFile(bytes, "${sheet.music.name}.opus", OGG_TYPE)
    return Ok(Unit)
}

internal const val OGG_TYPE = "audio/ogg"
