---
name: dev-server-is-mine
description: "While working in bonvoya, I build and run the dev server after edits (since 2026-12-21); skip it at a known compile gap"
metadata:
  type: feedback
---

On 2026-12-21 the navigator gave me the role of compiling and running the server after our edits, while we work in bonvoya: `tools/bonvoya/devServer.py refresh`. When the work stands at a known compile gap, skip it. `bonvoya.py serve` is mine as well, moon voyages included.

**Why:** it was theirs from 2026-12-18, then handed back for the Maiden voyage so edits are tried as we go.
**How to apply:** after an edit, refresh, fix what the build finds, and report the result. Tests are still not run unless asked; see [[tests-sparse-no-runs]]. If port 8080 is held by a server I didn't start, ask; see [[ask-to-stop-dev-instance]]. Related: [[bonvoya]].
