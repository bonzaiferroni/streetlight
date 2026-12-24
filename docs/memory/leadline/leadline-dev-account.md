---
name: leadline-dev-account
description: "Leadline's dev account is leadline_agent; its API key is kept in logs/leadline (gitignored)"
metadata:
  node_type: memory
  type: reference
  originSessionId: 6c1c58e0-ef6f-41e1-adec-a4fbbe69177c
  modified: 2026-10-11T18:48:06.349Z
---

Leadline's dev DB account is `leadline_agent`, an Agent answering to the navigator's account since 2026-12-20. It has no password. Its key is sent as `Authorization: Bearer <key>` with every API call and is kept in `logs/leadline` once the navigator issues one (account page, Agent tab, "New key"). A key lapses after 30 days without use. See [[agents-skeleton]].
