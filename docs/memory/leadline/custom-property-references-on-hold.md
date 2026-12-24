---
name: custom-property-references-on-hold
description: Kotlin references for custom properties (var(--x)) in stylesheets were put on hold; pairing definitions and reads matters
metadata: 
  node_type: memory
  type: project
  originSessionId: e5b9e1b8-0712-41f0-86eb-8a97f6a657c4
  modified: 2026-09-21T19:25:50.531Z
---

The bounty to reference Kotlin-declared custom properties (`Css.MaskUrl`, `KoalaStyle.*`, `MarkerStyle.TwinkleDelay`) in stylesheets is on hold as of 2026-09-21.

**Why:** Converting only the `var(--x)` reads, or only the definitions in `ThemeCss`, leaves the pair inconsistent, which the navigator called a regression. A `ThemeCss` attempt was reverted.

**How to apply:** Do not restart this without the navigator. If it returns, change definitions and reads together. Native attributes and properties stay literal CSS. Custom attributes and properties are the ones that get Kotlin references. See [[class-to-inline-style-analysis]] for the other convention from this work.
