---
name: initial-state-short-reach
description: "Seed models with initial state read before the view mounts when it is a short reach, rather than filling it async"
metadata:
  node_type: memory
  type: feedback
  originSessionId: a1775c9e-0000-4813-a792-b1292ab0134c
  modified: 2026-12-01T18:55:11.267Z
---

Standard approach (navigator, 2026-12-01): when a model's state can be read up front at short reach, the builder (e.g. `MusicStudio.setFocus`, which already awaits the sheet) reads it and hands it in as initial state, instead of the model starting empty and filling from a flow after mount.

**Why:** state filled after mount shifts layout mid view transition; the jump lands when the transition settles (seen with `MusicHost.studiesState` stretching the musicEditor formRow).
**How to apply:** when a view jumps as a transition settles, look for async-filled state first; carry the read in the focus/route value, seed the store, let the flow follow later changes. Related: [[watch-old-decision-baggage]].
