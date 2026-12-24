# Music Source

`MusicSource` unfolds a `MusicSheet` into one measure grid and, per track, a sorted list of `NotationEvent`s. It
replaces `NotationLayout` and the song walks that each consumer writes for itself. `MusicSheet` and `MusicSource` are
kept in sync. `NotationLayout` may drift until it is scuttled.

Bounty:
- `model`
  - **MelodyTrack.kt**, **ChordTrack.kt**, **LyricTrack.kt**, **DrumTrack.kt**, **Notation.kt**: 🍻
    - 🍻 `pickup` list replaced by `Notation.downbeat`, the beats into `notes` of the first downbeat
    - Invariant to hold: the downbeat falls between notes, never within one
  - **Notation.kt**: 🍻
    - `Arrangement.repeats` and `Arrangement.wait` (measures before the first downbeat; a pickup overlaps the wait)
  - **MelodyParser.kt**, **ChordParser.kt**, **LyricParser.kt**: 🍻
    - Read the pickup into `notes` and set `downbeat` to its beats
    - Write the notes before `downbeat` as the pickup segment
    - `LyricParser` alignment reads `notes` and `downbeat` in place of `pickup + notes`
  - **TrackNotation.kt** / **MusicParser.kt**: 🍻
    - Parse `-repeats` and `-wait` on arrangement parts
  - **Track.kt**: 🍻
    - Drop the automatic `repeatsOf`; repeats come only from `Arrangement.repeats`
  - **LyricLines.kt**: 🍻 scuttled to `lyricsOf`
    - `pickup` reads; fold into a lyric track's `TrackSource`
  - **SectionCell.kt**: 🍻
    - `repeatsOf` walk onto `MusicSource`
  - **musicSourceOf.kt**: 🍻
    - Measures: `MusicSource.measures` holds tick and beats from the song's sections; each `TrackSource` holds its
      event span per measure
    - Single-notation mode: the grid comes from the notation's own sections, without the song walk
    - Apply `wait` through `NotationPass.start`; `NotationPass` holds the `Notation` itself
    - Event identity: each event carries its `notationId` and index into `notes` (a drum, its beat index)
    - Melody tracks carry their lyric track's `VocalEvent`s
    - `name`, `duration`, lines (measure index spans, per track), `window` per track
  - **NotationSource.kt**: 🍻
    - Retire `NotationSource`, `NotationSpan` and `NotationLayout` into `MusicSource` and `TrackSource`
  - **notationLayoutOf.kt**, **NotationLayout.kt**: 🍻
    - Scuttle once its consumers read `MusicSource`
- `web`
  - **NotationFeedback.kt**: 🍻 feedback runs parallel to a track's events; drop `ExpectedNote` and `MeasureFeedback`
  - **StudySession.kt**: 🍻 `studyPassesOf` onto `MusicSource`
  - **LaneEditor.kt**: 🍻 `lanesOf` onto `MusicSource`
  - **ToneLayer.kt**, **MusicPlan.kt**: 🍻 tones from events; `pickup` reads and `repeatsOf`
  - **TrackEditor.kt**: 🍻 `shortfall` with no automatic repeat
  - **NoteDrag.kt**: 🍻 edits trace through event identity; `pickup` copy becomes an index into `notes`
  - **notationMeasures.kt**, **musicEditor.kt**: 🍻 draw from `MusicSource`
- Documentation 🍻 (music.ui README)

Reefs:
- A notation whose notes run past its length puts events in no measure
