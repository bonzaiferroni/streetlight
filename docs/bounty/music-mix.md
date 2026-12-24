# Music Mix

The mix was phased out with the move to explicit sections and notations. It returns later with a new purpose. Its last full form can be reviewed at commit `17de49b1` ("moved track types to individual files").

## What Went

- `Mix`, `MixId`, `mixOf`, `SectionClip` and `TrackSectionId` (`model/music`)
- `MixDao`, `SectionClipDao` (`model/studio`), `MixClient` and `Api.Mixes` (`model`); the server never served them
- `MixEditor`, `MixEditorLegacy`, `MixForm`, `MixIdbDao`, `SectionClipIdbDao` (`web/model`), and the `mixes` and `sectionClips` IDB tables
- `view/mixEditor.kt` and the Mix tab of `MusicStudioTab`
- `LaneEditorLegacy`, with the lane toggles (tones, mute, solo) and note drag views that read it

## What Stayed, Reshaped

- Clips bind to a track, or one of its notations, of a music as a `TrackClip`, kept by `TrackClipDao`
- `ClipEditor` and `ClipMic` replace `SectionClipEditor` and `SectionMic`, binding clips through `StudioDb`; `WaveShelf` reads the waves of a music's bound clips
- `Take` and `SongTakes` gave way to a `Map<TrackClip, MusicWave>`, and `PcmSample` is now `Wave`
- Clips play at the music's tempo and sounding key, which a mix used to hold
- The recorder and clip menus live in `view/trackRecorder.kt`, opened from the track focus and each notation card

## Leftovers

- `MixCss.kt` (`web/commonMain/view`) is no longer read
- The lane toggles and note drag want porting from `LaneEditorLegacy` onto `LaneEditor`
