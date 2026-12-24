---
name: dev-db-direct-sql
description: "Fix dev database data with direct SQL via psql, not Gradle tasks or Kotlin tools"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 1c13c9f6-148d-4c37-8f42-5f750e75eee0
  modified: 2026-10-03T21:25:52.079Z
---

When dev data needs fixing (backfills, cleanups), run SQL directly with psql against the local db (creds in `.env`: DB_USER, DB_PASSWORD; db `streetlightdb` on localhost:5432). Preview the affected rows first, then update. Don't write a Gradle task or tool for it.

**Why:** dev data isn't preserved, so one-off code is wasted weight. The navigator removed `backfillTags` for this reason (2026-10-03).
**How to apply:** reach for a coded task only when the fix needs Kotlin logic SQL can't do, and ask before writing one.
