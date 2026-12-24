---
name: missing-name-someone
description: "label a missing username \"Someone\" (not \"Guest\"); prefer omitting the cell when it reads better"
metadata:
  node_type: memory
  type: feedback
  originSessionId: fde39535-ad0c-4b8f-afe9-604d4c125d43
  modified: 2026-12-18T02:37:28.539Z
---

When a username is missing in the UI, label it "Someone". Where a missing name can simply be left out (e.g. an event's host cell), omit it instead.

**Why:** "Guest" now means a guest account with a real name; the navigator chose "Someone" on 2026-12-17.

**How to apply:** no "Guest" or "Former Guest" fallbacks; a deleted comment is the exception and reads "[deleted]".
