---
name: naming-reuse-plain-terms
description: "Extend an established name (NotationCell, linkCell) over coined terms (CellPass, frame); every new name, private helpers too, goes on the cargo list"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 7c0d046c-205a-4de2-a08d-f5e98888bbe3
  modified: 2026-11-21T20:22:37.264Z
---

When a new shape fits an established idea, name it after that idea, ideally a compound that extends the familiar name to the new data shape: `NotationCell` (a cell inside `SectionCell`), not `CellPass`. Coined single-use terms like `play` (a pass index) and `namedPicks` were flagged as cryptic.

**Why:** the association with the familiar name is usually exactly what we want readers to draw. My instinct has run the other way, avoiding a shared name to dodge confusion, and that instinct is usually wrong here.

**How to apply:** judge case by case, but default to extending the established name. Don't coin a new word to keep two things apart when they're the same kind of thing.

The same goes for properties: before adding one, check whether an existing property already says it (`isNotEmpty` over a new `isSounding` on a list-holder). Don't add a property the work doesn't need.

A new term from left field must never slip in unannounced: when a name is uncertain, put it on the cargo list, private helpers included. When the discussion already settled the shape and names, I can skip the list at my discretion. On 2026-12-10 I slipped `plainFrame`/`linkFrame`/`popoverFrame` into `cellGrid.kt` off-list; "frame" described nothing, and the right names were `plainCell`/`linkCell`/`popoverCell`, more specific kinds of the thing they build.
