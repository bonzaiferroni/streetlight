---
name: no-compose-app-runs
description: "Don't launch the compose desktop app to verify work; only when debugging or asked"
metadata:
  node_type: memory
  type: feedback
  originSessionId: b5467ee7-09d0-4325-a3ed-b1873106ae6a
  modified: 2026-10-24T15:20:41.676Z
---

Don't run `:compose:run` (or click through it with xdotool) to test finished work. Compile is enough.

**Why:** launched windows do unexpected things in the navigator's UI (orphaned JVMs and stray windows happened when `timeout` killed gradle but not the forked app). Verifying in the app is the navigator's role.

**How to apply:** run it only while debugging, or when asked to start it at the end of a job for the navigator to check. Related: [[theory-before-playwright]].
