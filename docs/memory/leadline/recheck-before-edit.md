---
name: recheck-before-edit
description: Re-read a file (or check its mtime) before editing it if time has passed since the last read; the navigator edits alongside
metadata:
  node_type: memory
  type: feedback
  originSessionId: 6c1c58e0-ef6f-41e1-adec-a4fbbe69177c
  modified: 2026-10-11T20:59:54.532Z
---

Before editing a file read earlier in the session, check whether it changed since (mtime via `stat`, or re-read the region). Scripted replacements of a whole block are the main danger.

**Why:** 2026-10-11, a python block-replace in homeShell.kt used a stale read and wiped the navigator's uncommitted picker tweaks (aspect, gap, card bg).
**How to apply:** for block replacements, re-read the target region right before editing; prefer Edit with exact strings, which fails on drift. The navigator commits work that must survive.
