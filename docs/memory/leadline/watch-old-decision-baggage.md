---
name: watch-old-decision-baggage
description: "When a fix fights the code, check whether an old decision's leftovers are the real pain point"
metadata:
  node_type: memory
  type: feedback
  originSessionId: a1775c9e-0000-4813-a792-b1292ab0134c
  modified: 2026-12-01T02:23:04.902Z
---

Navigator asked to keep an eye out for baggage from old decisions (2026-11-30). Examples that day: vocal strips sized in staff steps (a leftover from the staff grid), a pickup comment about a pane margin from the old line layout, and naming the whole flowBlock for transitions, which lifted the bleed above the top bar.

**Why:** fixes built on top of stale assumptions pile up workarounds; finding the old decision gives a simpler shape.
**How to apply:** when a fix needs special cases, ask what earlier choice forces them and say so briefly before patching around it.
