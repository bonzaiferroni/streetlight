# Background Mode

Replace `PageTheme.colorFlux: Boolean` with `backgroundMode: PageBackgroundMode` (None, Static, Flux), default Flux.

## Shape

- `PageBackgroundMode` enum in `PageDesign.kt`, `Labeled`.
- Flux: the hue animation runs. Static: no animation. None: no animation, and each light's radius set to 0.
- Both apply paths: `dom/page/applyTheme.kt` (live) and `PageTheme.toStyleSet()` (served).
- `ThemeEditor.backgroundModeState`; `themeForm` swaps the switch for a `switchMenu`.

## Steps

1. 🍻 Model: enum and field.
2. 🍻 Web: both apply paths, editor, form.
3. 🍻 Compile: `:web:compileKotlinJs`, `:server:compileKotlin`.

## Decisions

- No backfill: `jsonbConfig` ignores unknown keys, so a stored `colorFlux` is dropped and the page reads as Flux.
- None also stops the animation, since there are no lights to drift.
- The radius transitions, so switching to None shrinks the lights away.
