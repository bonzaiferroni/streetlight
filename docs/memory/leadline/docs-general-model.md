---
name: docs-general-model
description: "Package docs describe the general model in a few sentences; no constants, mechanics, or per-feature detail"
metadata:
  node_type: memory
  type: feedback
  originSessionId: d003a83d-649a-4755-9ce5-c78d13126446
  modified: 2026-11-01T17:34:23.237Z
---

Package docs state the general model and let the code carry the rest: no constant names/values, no step-by-step mechanics, no browser caveats, no account of how a part looks.

**Why:** the navigator said I was "straying into too much detail in the docs" (shineSurface/ShineSurface write-up, 2026-10-25). Again 2026-11-01 (feed type menu): docs that need amending on every style tweak "took on too many details"; the fix is to remove them, not keep them in step.

**How to apply:** a feature section is 2-3 sentences: what it is, the governing idea, where its cousin lives. When a doc keeps needing amendment as code is tuned, trim the friction-causing detail instead of updating it. Third time 2026-11-08 (SongMarkdown): I amended the same section on each of four code turns; a doc says what the code can't easily say, so a section that tracks every change is hugging the code. Fourth time 2026-12-06 (wizard title morph): a doc that needs a change when a transition is removed is tracking content too closely; correct for accuracy, but drop the detail rather than keep it in step. See [[kdoc-short]].
