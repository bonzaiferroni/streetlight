---
name: remove-diagnostic-logging
description: Diagnostic logging is temporary; strip it once the diagnosis/fix is complete
metadata:
  node_type: memory
  type: feedback
  originSessionId: 9c332576-fe40-485f-9d90-51fba728adc4
  modified: 2026-11-28T23:31:38.800Z
---

Logging added to diagnose a bug is removed as routine cleanup once the fix is confirmed. Mark it with a `td:` note when adding it.

**Why:** the navigator treats it as standard post-fix cleanup.
**How to apply:** after the navigator confirms a fix works, offer or do the removal of the diagnostic logs in the same breath.
