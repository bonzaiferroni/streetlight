---
name: look-up-code-first
description: Search the code for an existing field or type before asking the navigator whether it exists
metadata:
  type: feedback
---

Before asking whether the model has a field (e.g. a capo on `Music`), grep for it; ask only about choices the code can't answer.

**Why:** navigator, 2026-12-07: "you should definitely know about those, that's our final output. Code lookup is free."

**How to apply:** when a question hinges on what exists in the model or UI, search first and state what you found; MusicSheet/Music/Track are the final output and worth knowing well.
