---
name: ask-to-stop-dev-instance
description: "When the navigator's running dev build is in the way, say so and ask them to stop it; don't copy the project to work around it"
metadata:
  node_type: memory
  type: feedback
  originSessionId: 35227699-08eb-4733-b26e-96f87ef53edc
  modified: 2026-11-10T21:46:14.514Z
---

When the navigator's running dev instance (the continuous `jsBrowserDevelopment` build or the server on :8080) blocks something I need to run, such as a build timing or a clean, tell them it is in the way and ask them to stop it. Do not copy the project elsewhere to work around it.

**Why:** On 2026-11-10, to time builds with `kotlin.incremental.js.ir` off without disturbing the continuous build, I rsynced the whole project (9.3G) into the scratchpad. The navigator called that "a little excessive" and said: "Next time let me know that my dev instance is in the way and I'll stop it for you."

**How to apply:** Check for a running Gradle build before a build-affecting command. If one is running and would contend or skew the result, stop and ask in one line. Related: [[kotlin-js-ic-stale-mangled-names]], [[tests-sparse-no-runs]].
