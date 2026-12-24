# Music Studio

Notes for picking up the music studio in a fresh session. Next bounty: interaction with the notes in the track editor's notation, so either part can edit a track.

## Map

- **Domain** `model/.../streetlight/model/music/`: `Song`, `Music`, `Track` (`ChordTrack`, `MelodyTrack`, `LyricTrack`, `DrumTrack`, each named by a unique `trackId: TrackId`), `Section` (`Progression`, `Phrase`, `Stanza`, `Groove`, each with `measuresPerLine`), `Arrangement`.
- **Text** `music/text/`: a `FooParser` per track. `read(trackId, text, time)` and `write(track, time)`. Shared layout in `TrackNotation.kt`: `readTrackText`, `toSegments`, `pickupProblemOf`, `measureProblemOf`, `lengthOf`, `fractionSuffixesOf`, `writeMeasures`. Each parser keeps its own tokens private.
- **Presentation** `music/ui/SectionNotation.kt`: `SectionNotation` (measures, pickup, `pickupVocals`, `hasStaff`, `measuresPerLine`, `measureTicks`), `NoteNotation`, `VocalNotation`, `lines()`, `staffWindowOf(track, key, dragRoom)`, `sectionNotationOf` (lanes, any section incl. arrangements), `sectionNotationsOf` (editor, defined sections only, no drag room).
- **Web model** `web/.../web/model/`: `MusicStudio` (song list, `notationStyleState`, `notationViewState`, both `localStoreOf`), `MusicEditor` (tracks by `TrackId`: `trackState(id)`, `toggleTrack`, `renameTrack`, `removeTrack`, `newTrackId`, open set `openTracks: Set<TrackId>`; index accessors remain for `LaneEditorLegacy`), `FooEditor` per track (text field ⇄ track), `LaneEditorLegacy`, `TrackPlayer`, `NotationView`.
- **Web view** `web/.../web/view/`: `musicEditor.kt` (Arrangement tab: style and view menus, track list in `orderColumn`, `trackRow` with grip and Play/Edit/Remove, `trackEditor`, `notationPanes`, `sectionList`), `sectionMeasures.kt` (strip, staff, bars, notes, syllables), `laneEditor.kt`, `MeasureCss`, `LaneCss`, `StudioCss` (notation panes grid).
- **Koala** new this voyage: `dom/layout/orderColumn.kt` + `layout/orderColumn.kt` (keyed column, `OrderHandle.grip`/`startMove`, pointer capture on the column, FLIP slide via `element.animate`, Escape cancels), `dom/markdown/textEditor.kt` (contenteditable plain text, grows with its lines, `MutableTap<String>` core, markdown overload, `spellcheck`). The old textarea one is `dom/component/textAreaEditor.kt`.
- **Example song** `docs/songs/amazing-grace.md`: the text of every track, with `Song` arrangements and lyrics as `VerseA VerseB VerseC`.

## Editor Notation Layout

- One strip per text line (`SectionNotation.lines()`), a measure the same width on every line, a beat at most `MAX_BEAT_UNITS` (6) units.
- Left room: a tick margin (widest pickup or sixteenth staff lead) plus fixed `HEAD_ROOM_UNITS` (2.4) padding for the first head and its sharp.
- Each line on a `ZenBg` band, 2px apart. The editor window has no drag room; the lanes keep `DRAG_ROOM_STEPS` (2). Notes can't be grabbed in the editor yet: `sectionList` passes no `onNote`.
- Panes: text, notes, errors in one column; at a container width of 960px with `NotationView.Both`, text and errors left, notes right.

## Lanes Layout

- Staff starts a sixteenth ahead of its section (`staffLeadShare`), bars at both ends; an inner bar sits halfway between a near last note and the downbeat. Notes always sit on their true onset.
- Repeated sections fade notes and syllables only. Lyric lanes have no staff; a syllable's left edge meets the left edge of a head on its onset.
- Note dragging lives in `laneEditor.kt` (`startNoteDrag`, pointer capture on the note).

## Lyrics

- Duration model, after jianpu: `word`, `syl-`, `_` hold, `0` rest, `\` `\\` `.` lengths, a quarter by default.
- `LyricParser.read` takes an optional `melody`; `LyricEditor` passes the song's first `MelodyTrack`. The check pairs stanza and phrase by section name only, so arrangements like `Song: VerseA VerseB` go unchecked. Held: lyrics may yet move inside `MelodyTrack`; a `Melody: Foo` property was floated.
- Not done: hyphens/extenders in rendering beyond the raw `syl-`, jianpu-ly export.

## Decisions

- Arrangements are one line, `Song: VerseA VerseB`; `Capo:` is reserved and read anywhere.
- Track settings that aren't music (style, view) live in `MusicStudio` under their own local keys; gather into one `StudioSettings` at a third.
- Play in a track's action bar toggles: plays that track or stops any playback. Lyrics have no Play.
- Docs were held while the look was tuned. `streetlight.model.music.text.md` covers the lyric notation and one-line arrangements; nothing yet covers `orderColumn`, `VocalNotation`, `lines()`, `NotationView` or `TrackId`.

## Reefs

- `localStoreOf` has no catch: a stored shape change throws on load. Every model change to stored types needs a console backfill (`streetlight.song-db`).
- The lane lead-in is measured from sounding tones, so a lyric pickup earlier than every melody pickup could clip.
- Old lyric data with uneven even-split lengths can't be written exactly; a word ending in `.` reads as dotted.
- `textEditor` reads `innerText`, which can carry a trailing newline from contenteditable.

## Open

- Interaction with notes in the editor notation (next bounty). The editor's window will want drag room back when it lands.
- Docs pass over everything above once the notation settles.
- No parser tests yet, by the navigator's word, until the model settles.
