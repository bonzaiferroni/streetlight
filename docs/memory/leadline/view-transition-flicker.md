---
name: view-transition-flicker
description: unsolved subtle dim during view transitions on desktop Chrome/Firefox; what was ruled in and out (2026-11-11)
metadata:
  node_type: memory
  type: project
  originSessionId: a7ad23e4-2b2c-46dd-a49f-e92dec5ec0e0
  modified: 2026-11-11T18:46:02.314Z
---

Unsolved, parked 2026-11-11. During any view transition, desktop Chrome and Firefox show a subtle page dim; text also wiggles depending on scroll position. Neither shows on the navigator's mobile device.

- Ruled in: needs translucent card fills (`--card-bg`, 40%) over a lighter backdrop; opaque cards or no card fill → no dim. A flat lighter `body::before` color still dims, so the glows' gradients are pardoned.
- Ruled out: `--force-color-profile=srgb`, button hover `glow-shadow`, the old root snapshot (`::view-transition-old(root) { display: none }` kept in StylesCss, harmless).
- Headless Playwright (SwiftShader and RTX GPU) never reproduces it: snapshots pixel-exact, and its scroll lands only on whole pixels. Probe scripts were in the session scratchpad.
- `devicePixelRatio` is 1 on the desktop, so fractional scaling is out.
- Text wiggle cause found: a fractional scroll offset (Firefox, after a scrollbar drag); `scrollTo(0, Math.round(scrollY))` removed it. Fix held off: rounding `scrollTop` in `Document.viewTransition` would cancel smooth scrolls mid-glide. Revisit if it shows more widely.

**Why:** saves re-running the same probes when the navigator returns to it.
**How to apply:** start from the untested lead, then translucency × backdrop brightness. Related: [[theory-before-playwright]].
