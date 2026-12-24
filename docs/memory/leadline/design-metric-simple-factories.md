---
name: design-metric-simple-factories
description: "data-shape work is judged by short, obvious factories with no adapter types; look upstream first"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 9c332576-fe40-485f-9d90-51fba728adc4
  modified: 2026-11-28T02:05:48.361Z
---

When consumers' factories get convoluted, the navigator wants the shape upstream scrutinized first, not the factories patched. Success is short, obvious factories with no adapter or intermediate types (e.g. `ExpectedNote`, `measureBounds`), facts stored once, invariants written down.

**Why:** the MusicSource refactor (2026-11) replaced NotationLayout this way; unfolding Music once made every downstream consumer a thin mapping, net smaller despite new features. The navigator called it "the kind of thought that was wanted to begin with."

**How to apply:** when a new consumer needs a translation layer, ask whether MusicSource should carry it instead; raise intermediates as questions before writing them. See [[no-pair-returns]].
