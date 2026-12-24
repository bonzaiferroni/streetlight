---
name: studio-editor-stage-plan
description: "Agreed shape for the music studio editors (divas, initial values, exit saves, read-after-write); StaffNotation refactor next"
metadata:
  node_type: memory
  type: project
  originSessionId: 67e58fee-e0c5-4345-9ec6-a717ac53d61a
  modified: 2026-11-19T23:35:01.923Z
---

Settled 2026-11-19 for the web music studio editors (MusicEditor, TrackEditor, NotationEditor, LaneEditor):

- Diva rule: one editor on stage at a time; `lazyTransTabs(isCached = false)` lets LaneEditor enter and exit too.
- Each editor takes its owned data as an initial value and only writes it to the db (db-cached, not db-partnered). MusicEditor takes a Music, TrackEditor/NotationEditor a Track, LaneEditor a MusicSheet.
- Context arrives as an initial MusicSheet snapshot handed in by the spawner, not a db read or a tap. Derived context (e.g. lyric slices that follow the own notation's length) is computed by the editor from its own state. The MusicContext/MusicSession idea is parked until a firmer shape appears.
- Redundant read: an editor re-reads its owned data on init to catch a late exit save; IdbTable reads wait on `IdbDb.awaitWrites()`.
- Exit save: choose either `onDispose { appScope.launch { save() } }` (guaranteed ahead of the next read) or the `saveChanges` finally (order not guaranteed) — still undecided.
- Next: the navigator refactors the StaffNotation factory (lyric lines shouldn't be full StaffNotations; NotationEditor builds every notation to keep one).

**Why:** a stale echo appears wherever a field is both edited locally and collected from the db; this shape gives each piece of state one owner.
**How to apply:** check new editor/model work against these rules; raise any departure as a question. See [[vm-no-vm-deps]].
