---
name: no-generate-migration
description: Never run generateMigration or list it as a bounty item; the navigator handles migrations
metadata:
  node_type: memory
  type: feedback
  originSessionId: fc071802-0ba7-4af6-b999-8827000b2f7f
  modified: 2026-10-02T16:07:27.586Z
---

Never run `generateMigration` directly, and don't stage it as a bounty item.

**Why:** Navigator said so outright (2026-10-02) when I listed a V7 migration item.
**How to apply:** Schema changes stop at table/DTO code; leave migrations to the navigator.
