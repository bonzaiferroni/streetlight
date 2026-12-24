---
name: no-pair-returns
description: avoid Pair returns; a function returns one whole idea; scrutinize structure first
metadata:
  node_type: memory
  type: feedback
  originSessionId: 9c332576-fe40-485f-9d90-51fba728adc4
  modified: 2026-11-27T20:41:34.159Z
---

Don't reach for `Pair<A, B>` returns. A function should return one whole idea, or a list of them. When a second value turns up, first ask whether it's a property of the principal type; otherwise name a new type (e.g. `NotationStart`) holding both.

**Why:** the navigator treats a pair as a sign the structure hasn't been thought through (it came up shaping NotationSource, where `Pair<NotationLayout, Int>` passes had grown in three places).

**How to apply:** when proposing a signature, name the type instead of offering a pair; flag existing pairs you touch as candidates, per [[naming-reuse-plain-terms]].
