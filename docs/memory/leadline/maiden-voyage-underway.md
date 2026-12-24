---
name: maiden-voyage-underway
description: "Launch voyage sailing since 2026-12-21: bounties worked as item sweeps, table changes before fresh migrations"
metadata:
  type: project
---

Maiden voyage (`bonvoya.py show`) is the road to deployment, started 2026-12-21 with 13 bounties. How it is worked is under Voyage in `docs/AGENTS.md`. Bounties that change tables (guest sweeper, reports) come before the fresh migrations.

**Why:** the clean slate then holds their schema from the start.
**How to apply:** at a session's start, run `bonvoya.py show maiden-voyage` and take up the item underway. Related: [[bonvoya]], [[db-reset-before-launch]].
