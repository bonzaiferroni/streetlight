---
name: prose-review-scope
description: "In line-by-line English review, judge only the passage given; don't flag conflicts with unedited sections"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 0a478a52-1dd2-43df-ae85-0943d6c654a5
  modified: 2026-10-31T19:48:09.992Z
---

When the navigator walks a doc passage by passage for `docs/english-style.md`, critique only the passage in hand. Don't raise conflicts with sections not yet edited, and don't apply Strunk's positive-form rule where the negation is the point (e.g. "does not require an account").

**Why:** The navigator called flagging unedited sections a nuisance; they handle the doc in order and edit lightly between turns.

**How to apply:** Fewer, in-scope notes. Re-read the file before any edit, since they make unannounced changes.
