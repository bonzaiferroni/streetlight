---
name: kdoc-short
description: "KDoc needs a boarding pass: only where name+signature don't say it all; short, covers params"
metadata:
  type: feedback
---

Check each KDoc's boarding pass before writing it: a declaration whose name and signature say it all goes bare — state data classes (`FooState`), a model's state taps (`clipsState`), self-named helpers (`newEventEdit`, `pick`, `searchEvents`), a getter over a local, a plain constant. Noun-phrase openings, never "What…/How…". When one is earned, keep it short, cover the params as `[param]`, and leave out how it works.

**Why:** 2026-11-16 navigator stripped KDocs off TrackClipEditor's state taps so they group visually; naming carries them. 2026-11-09 trimmed a paragraph-long MixEditor class KDoc (class KDocs: a sentence or two, params only). Navigator trimmed a long KDoc on cityEntityQuery (params still wanted); 2026-10-29 flagged a wh-clause KDoc and later `newEventEdit`'s, asking me to raise my threshold and prune the bad examples.
**How to apply:** Before each KDoc ask "does the name already say this?"; a better name often replaces the KDoc (e.g. `resumeEdit` over a doc on `editEvent`).
