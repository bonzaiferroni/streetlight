---
name: flag-agent-auth-changes
description: "Raise a bright flag before any drastic change to how agents sign in, such as new data stored for it"
metadata:
  type: feedback
---

Any drastic change to how agents authenticate gets a prominent flag at the top of the reply, above the ordinary summary. Storing additional data in the database for it counts as drastic.

**Why:** the navigator (2026-12-20) walked through the shape and approved it because it fits the existing structure: the key is a session token sent as `Authorization: Bearer`, and only its hash is stored in the session table.
**How to apply:** flag before editing, not after. Covers a key table, scopes, passwords for agents, a sign-in endpoint. See [[agents-skeleton]].
