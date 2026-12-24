---
name: streetlighter-in-messages
description: User-facing messages say "streetlighter", never "star"; wizard alone uses Gold, share buttons use Accent
metadata:
  type: feedback
---

Text shown to users calls a user a "streetlighter", not a "star". `Star` stays the name in code and KDoc. Gold is so far kept for the wizard button; share buttons use `Accent`.

**Why:** the navigator corrected both on 2026-12-19, during the Music Bridge sweep.
**How to apply:** check new strings for "star", and list each message in the cargo list, see [[cargo-list-before-functions]].
