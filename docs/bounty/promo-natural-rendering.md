# Promo Natural Rendering

Long bounty. Capture promo shots from the browser's own rendering, so CSS transitions, timers and coroutines run as they do in the app, on a deterministic clock that keeps every frame on time.

## Shape

- Chrome headless shell in deterministic mode: `HeadlessExperimental.beginFrame` advances virtual time one frame and returns the rendered image.
- Input is dispatched between frames, so it lands as it would in a live page.
- The camera crops and scales each frame after capture, from a viewport rendered at a raster scale that covers the closest shot.
- `promo.mjs` holds the general pipeline; what only the map shot needs moves into `fizzbuzz.mjs`.

## Steps

1. 🍻 Probe: `beginFrame` with Playwright's headless shell; a transition advances between frames.
2. 🍻 `promo.mjs`: launch with begin frame control, frame stepping, post camera, pointer.
3. 🍻 `theme.mjs` on the new pipeline.
4. 🍻 `fizzbuzz.mjs`: keep its own clock-freeze machinery, or move it to the new pipeline.
5. 🍻 Documentation.

## Decisions

- Virtual time (`Emulation.setVirtualTimePolicy`, `pauseIfNetworkFetchesPending`) advances JS one frame before each `beginFrame`; without it timers run on the wall clock while transitions run on frame time.
- Input is sent through `Input.dispatchMouseEvent` without waiting, then the frame is drawn; under begin frame control an input waits for the next frame.
- The camera crops after capture with sharp, at integer device pixels; at DPR 2 the error is under a quarter output pixel.
- Fizzbuzz keeps its clock-freeze machinery, now local to `fizzbuzz.mjs`; it cannot be tested on the studio until its data is seeded.
- The studio sizes the window with `--window-size` and `--force-device-scale-factor`; a frame is drawn on the window's surface, so Playwright's emulated viewport and DPR do not reach it.
- `uiScale`, `tapPointer` and `hiddenPointer` moved to `fizzbuzz.mjs`, the only shot using them.

## Progress

- Probe: a 1s transition advanced exactly 10px per 33ms frame; `performance.now` advanced 33ms per frame.
- The theme drag now carries the background: `--rho-x` eases 18% → 81.5% → 80% behind the pointer, with the real bounce.
- `out/theme-fast-2.webm` and `out/theme-2.webm` (full, 0.51MB) captured on the studio.

## Questions

1. The close shot on Background shows little page background: the field's box is opaque and the form card covers the middle of the page, so a light's glow shows only at the frame's edges. Recommended: frame the close shot wider, from the left page edge across the field, so the glow behind the left column is in view as the lights move.
