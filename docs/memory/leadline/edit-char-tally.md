---
name: edit-char-tally
description: "After each edit, report the character delta, numbers only, with a running net vs HEAD"
metadata:
  node_type: memory
  type: feedback
  originSessionId: a1775c9e-0000-4813-a792-b1292ab0134c
  modified: 2026-11-30T17:02:15.972Z
---

After each edit, report the character delta: this edit, and the running net against HEAD (READMEs excluded). Numbers only, no description. Format per docs/AGENTS.md Session Reports: `**Delta:** +X (net +Y)`; number any questions raised.

**Why:** Navigator tracks code growth edit by edit; extra words add noise.
**How to apply:** Measure the working tree against HEAD before and after each edit (wc -m against git show HEAD:file). The tally resets when HEAD moves.
