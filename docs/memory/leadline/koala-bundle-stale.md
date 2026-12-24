---
name: koala-bundle-stale
description: inline onclick globals (toggleRootModifier etc.) come from the separate koala.js bundle; a stale bundle silently breaks them
metadata:
  node_type: memory
  type: project
  originSessionId: a7ad23e4-2b2c-46dd-a49f-e92dec5ec0e0
  modified: 2026-11-11T17:12:40.139Z
---

Markup handlers like `toggleRootModifier`, `applyRootSwitch` and `scrollToId` are registered by koala's own `Main.kt` into `koala.js`, a bundle separate from the web app. When one "stops working" with sound code, suspect a koala bundle that needs a rebuild before chasing the code (2026-11-11: theme toggle).

**Why:** a wild goose chase through the theme toggle wiring turned out to be a stale koala build.
**How to apply:** for a dead inline handler, ask whether koala was rebuilt first. Related: [[kotlin-js-ic-stale-mangled-names]].
