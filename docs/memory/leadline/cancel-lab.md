---
name: cancel-lab
description: "Accompaniment cancellation lab in tools/cancelLab; gathering real takes since 2026-12-16, Kotlin not started"
metadata:
  type: project
---

`tools/cancelLab` prototypes removing known accompaniment from mic audio for Mix and NoteListener. Findings live in its `notes.md`; takes the navigator records through `gather.html` (gather.py, port 8767) land in `data/cancel/takes`.

**Why:** the navigator wants cancellation without relying on headphones; some bleed being faint is fine, it is the problem itself, not a warning.
**How to apply:** read notes.md first. Related: [[web-lab]], [[listen-lab]], [[next-session-header-and-tests]].
