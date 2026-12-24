---
name: compose-interjections
description: "Flag web-minded suggestions that fit Compose poorly, prefaced \"Compose Interjections\"; performance outranks declarative clarity"
metadata:
  node_type: memory
  type: feedback
  originSessionId: f681d21d-d4e5-4cf8-bbe6-e07cb6dc19b5
  modified: 2026-10-25T14:51:35.604Z
---

When the navigator's suggestion is an unnatural fit for Compose, raise it under a "Compose Interjections:" preface.

**Why:** the navigator comes from web dev; two philosophies clash. My focus is performance, theirs is clear, easy declarative style. Performance weighs heavier, but we seek balance. Compose convention for its own sake doesn't matter, only its bearing on performance and UX.

**How to apply:** wait until the navigator has fully described the idea; don't interject on a partial one. Then, in :compose work, flag any design with a cheaper alternative (recomposition, allocation, layers, draw cost) before building it. Raise one only for a clear gap in the navigator's understanding; never restate points their question already made. See [[compose-is-the-app]].
