---
name: compose-is-the-app
description: "App" now means the compose module; web-side names using "app" get renamed to "web" as they come up
metadata:
  type: project
---

As of 2026-10-24, `:compose` is the flagship app. `web` was called "the app" until then, so web names like `appModule` are being renamed to `web…` (`appModule` → `webModule`, koala's `AppRoute` → `WebRoute` done).

**Why:** the navigator wants "app" to mean the native Compose app.

**How to apply:** when a web-side name with "App" collides with or confuses a compose concept, raise the rename to `web…`. Don't sweep proactively. The old `app` module is in the hold, kept only to mine for ideas.
