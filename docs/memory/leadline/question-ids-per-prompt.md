---
name: question-ids-per-prompt
description: Question ID numbering restarts at 1 in each reply; ids are scoped to the prompt
metadata:
  node_type: memory
  type: feedback
  originSessionId: 7d6ca3fa-75b9-4234-b7e6-41142e52bded
  modified: 2026-12-12T17:01:54.375Z
---

Question IDs start anew at 1 with each reply; they are scoped to that prompt, not the session.

**Why:** Navigator answers by number against the latest reply only.
**How to apply:** Every reply's **Questions:** list begins at 1.

Item reports carry numbered questions. Never number the go-ahead itself ("shall I make it so?"): it is always understood, and the navigator gives the greenlight or another signal unprompted.
