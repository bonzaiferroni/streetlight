package streetlight.model.studio

/** The songs a user keeps on the device, with their music, tracks, clips, studies and progress, one DAO for each. */
interface StudioDb {
    val song: SongDao
    val music: MusicDao
    val track: TrackDao
    val trackClip: TrackClipDao
    val clip: ClipDao
    val study: StudyDao
    val progress: ProgressDao
}
