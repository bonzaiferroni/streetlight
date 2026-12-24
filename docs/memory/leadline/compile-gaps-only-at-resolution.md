---
name: compile-gaps-only-at-resolution
description: "Don't list expected compile gaps or warnings during bounty progress; only real gaps at resolution"
metadata:
  node_type: memory
  type: feedback
  originSessionId: fc071802-0ba7-4af6-b999-8827000b2f7f
  modified: 2026-10-02T16:32:59.109Z
---

Don't list expected or speculative compile gaps while a bounty is in progress. Unfinished work's gaps are understood. List Compile Gaps only when the bounty resolves, and only if there are any.

**Why:** Navigator corrected me (2026-10-02) after I listed warnings and a possible missing dependency for a scaffold.
**How to apply:** Leave compile chatter out of progress replies.
