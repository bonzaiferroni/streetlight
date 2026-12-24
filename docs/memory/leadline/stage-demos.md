---
name: stage-demos
description: "Stage porthole [demo] links with dev content (as leadline_agent) so the feature can be tried at once"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 1cda7715-db72-428a-b38c-5a4f24fb9e40
  modified: 2026-12-22T18:33:33.014Z
---

A [demo] link must land on something the navigator can actually interact with. When the feature needs content (e.g. another streetlighter's post to report), create it in the dev DB first, as leadline_agent via the API, and link to where it shows.

**Why:** 2026-12-22 the report demo pointed at a page with nothing reportable; the navigator, signed in as a guest, couldn't try the feature. Dev DB, so mock data is fine.
**How to apply:** before putting an item with a demo in the porthole, check the demo page shows the UI in question for the navigator's (non-owner) view; seed content per [[promo-content-via-api]] and [[leadline-dev-account]].
