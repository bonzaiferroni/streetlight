---
name: vm-no-vm-deps
description: Read docs/mvvm-style.md before writing a web model; never pass a viewmodel into another model
metadata:
  type: feedback
---

A web model gets the services and taps it needs (e.g. `Tap<MusicSheet>`, `StudioDb`), never another viewmodel (`MusicEditor`, `TrackClipEditor`). A function on one model that exists only to serve another model is the symptom. Models declare a `FooState` and copy upstream taps/flows into it in `init` (`reactIn` for taps).

**Why:** 2026-11-16 I wrote TrackClipEditor taking MusicEditor and ClipEditor taking TrackClipEditor without reading mvvm-style.md (linked from the web model README); that antipattern is what sank the legacy editors.
**How to apply:** Read docs/mvvm-style.md before any web model work; check constructor params for viewmodels before finishing. Related: [[kdoc-short]].
