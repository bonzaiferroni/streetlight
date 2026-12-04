package streetlight.model.studio

/**
 * The songs a user keeps on the device, with their music, tracks, clips, listen clips, studies, progress and mixes, one
 * DAO for each.
 */
interface StudioDb {
    val song: SongDao
    val music: MusicDao
    val track: TrackDao
    val trackClip: TrackClipDao
    val listenClip: ListenClipDao
    val clip: ClipDao
    val study: StudyDao
    val progress: ProgressDao
    val mix: MixDao
}
