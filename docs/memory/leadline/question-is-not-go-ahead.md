---
name: question-is-not-go-ahead
description: "A \"can we…?\" question from the navigator is a question, not an order to make the change"
metadata:
  node_type: memory
  type: feedback
  originSessionId: b2163860-4e7f-4627-87ae-dd78939eaa47
  modified: 2026-10-07T21:46:33.188Z
---

When the navigator asks "can we let X go?" or similar, answer the question; don't edit or delete until they say "make it so" or stage a bounty.

**Why:** I deleted the PointMarkerBody files (2026-10-07) when they had only asked whether clusterElement could go.

**How to apply:** Questions get answers and a recommendation; changes wait for an explicit go-ahead (or fast-bounty mode).

A go-ahead paired with a question the edit hinges on ("aye, rig it — why X over Y?") also waits: answer, discuss, then edit. Happened 2026-12-04 with the historyKey edit.

"Do you reckon…?" mid-discussion is also a question, and schema/DB changes need extra care to be on the same page first. Happened 2026-12-18: I renamed event.scout → host and altered the dev DB on a question.
