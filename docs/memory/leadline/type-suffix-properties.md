---
name: type-suffix-properties
description: name type properties with a suffix (trackType), never bare `type`; bare `type` collides with the JSON class discriminator
metadata:
  type: feedback
---

Name a property that holds a kind with the type suffix, as `trackType`, never a bare `type`.

**Why:** the navigator names type properties this way, and a bare `type` on a subclass of a polymorphic sealed type (Track) breaks kotlinx JSON, whose class discriminator is `type` (2026-12-05).

**How to apply:** any new enum-valued "kind" property gets a `…Type` name, above all on serialized polymorphic classes.

**Exception:** a kind with a plain noun of its own takes it: `MelodyTrack.instrument: MelodyInstrument`, `PolyTrack.instrument: PolyInstrument` (renamed from `melodyType`, 2026-12-15).
