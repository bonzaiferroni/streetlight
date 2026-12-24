---
name: safe-shell-commands
description: "Write bulk shell edits so the harness doesn't flag them as unsafe; no dry runs needed"
metadata:
  node_type: memory
  type: feedback
  originSessionId: f840c88f-dda7-4b89-9c07-90f93ca065e1
  modified: 2026-11-14T15:55:52.451Z
---

Write bulk shell commands (perl -pi, mv loops) in a shape the harness won't flag for confirmation: explicit file lists or globs, quoted expansions, no computed in-place edits over unquoted variables. Dry runs are not needed.

**Why:** The navigator got an "unsafe command" warning on a perl -pi over an unquoted zsh expansion and asked for safer commands, not previews.

**How to apply:** Prefer the Edit tool or a script file under the scratchpad invoked with plain arguments; skip preview passes unless the change is risky.
