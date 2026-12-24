---
name: db-reset-before-launch
description: "Before the site is published the database is reset with a fresh migration table, so don't write migrations now (2026-12-17)"
metadata:
  type: project
---

Before launch the navigator will reset the database and start a fresh migration table. Schema changes until then go in the Exposed table definitions only.

**Why:** existing data isn't kept, so a migration, or a data move for existing rows, is wasted work. The navigator said "slow your roll on the migrations" when I proposed a V7.
**How to apply:** don't propose or write migrations, or plan around existing rows. Ask whether the reset has happened before assuming migrations matter again. Related: [[no-generate-migration]], [[dev-db-direct-sql]].
