---
name: headless-and-db-checks
description: "Run Playwright headless unless headed is needed; verify data with the DB, not the browser"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 6a20e644-7c34-4602-8c74-65f0e56258df
  modified: 2026-10-12T16:43:04.221Z
---

Run Playwright headless by default; use headed only when it's needed (e.g. the GPU for the fizzbuzz map shot in `tools/promo/fizzbuzz.mjs`). Don't open a browser to check data at all: query the dev DB instead (see [[dev-db-direct-sql]]). Only reach for Playwright when working with the UI itself.

**Why:** headed windows make the navigator's UI jumpy (2026-10-12), and a DB probe answers data questions faster.
**How to apply:** after creating content by API ([[promo-content-via-api]]), confirm it with psql; keep `headless: false` out of scripts unless the task needs it.
