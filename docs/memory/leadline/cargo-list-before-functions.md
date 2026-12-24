---
name: cargo-list-before-functions
description: "Show a Cargo List before an edit that brings in functions, such as starCheck in viewTalkLog (2026-12-17)"
metadata:
  type: feedback
---

Before an edit that brings in a function or type, present it on a Cargo List (docs/AGENTS.md) and wait for approval. This came up over `starCheck`, which already existed in `streetlight.web.interop` but was new to `viewTalkLog.kt`, so mark which names are new and which are already aboard.

**Why:** the navigator ("Cargomaster") wants to clear names before they land in the code.
**How to apply:** end the plan for each item with **Cargo:**, or say it needs none. Related: [[naming-reuse-plain-terms]], [[navigator-first-swing]].
