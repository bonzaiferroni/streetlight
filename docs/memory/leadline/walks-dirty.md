---
name: walks-dirty
description: When an edit changes a walked UI path, reopen its walk in the quests voyage as dirty (2026-12-23)
metadata:
  type: feedback
---

The walks are recorded in the Walks leg of the bonvoya `quests` voyage (done = clean). When work in any session changes the interface along a walked path, reopen that walk with `bonvoya.py open "<walk>" "<the change>" -v quests`, so a moon voyage walks it again. Walks take no keep/toss verdict; I walk what I deem useful, the report is a record at `logs/moon/walks/<path>/report.md`, hung on the walk's card (`moon.py done --doc`). A finding with a clear fix goes in a Moon Stash (deployed Kotlin may now change on a moon voyage, for clear fixes only, no schema or sign-in); an unclear one in a moon bounty.

**Why:** the navigator wants walks kept current without having to track them.
**How to apply:** after an edit with UI impact, check the Walks leg for a path it touches. Related: [[moon-voyage]], [[bonvoya]].
