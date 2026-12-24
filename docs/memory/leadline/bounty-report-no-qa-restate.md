---
name: bounty-report-no-qa-restate
description: Bounty completion report omits already-answered questions and their answers
metadata:
  node_type: memory
  type: feedback
  originSessionId: b2163860-4e7f-4627-87ae-dd78939eaa47
  modified: 2026-10-07T15:14:10.659Z
---

When reporting a completed bounty, don't restate questions the navigator already answered, nor their answers.

**Why:** The navigator has them covered; restating is noise.

**How to apply:** In the completion reply, drop answered Questions entirely; keep only open ones, reefs and compile gaps.
