---
name: username-roller-lab
description: tools/usernameRollerLab shapes UsernameRoller (Choose for me); templates drawn by share of names, 16-char cap
metadata:
  type: project
---

`tools/usernameRollerLab` (2026-12-23) holds the dictionaries and templates for `UsernameRoller`, the Kotlin port charted as an item sweep for the Username suggestions bounty.

Decisions: pure random draw with a database check and redraw (no counter); a template is drawn by its share of all names; names capped at 16 characters; themed dictionaries per part of speech, combined per slot; silly or exotic is fine, baffling is not. Target was 1M+, now ~2.4M.

**How to apply:** the navigator edits the word lists; I run tallies and samples. Related: [[bonvoya]], [[maiden-voyage-underway]].
