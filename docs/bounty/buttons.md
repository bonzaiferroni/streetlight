# Buttons

Long bounty: introduce buttons and button content.

## Shape

- `Button(text, onClick, modifier, style, flair, isEnabled)` in `streetlight.compose.view`, the cousin of the web's `btn` and `button` as one.
- `ButtonStyle`: Primary, Accent, Secondary, Zen, Danger, after `ButtonCss`.
- Built on foundation's `clickable` with `Role.Button`, no indication, the hand cursor, and `dropShadow` for the glow.
- The content: the flair's small icon at 75% before the uppercase text, in `small` at medium weight.
- First consumer: the Create a Galaxy button of the home view's leading section.

## Decisions

- `KoalaColors` gained `primaryButton` and `accentButton` (the web's `oklch` lightness and chroma scaling, through Oklab), `grayBg`, `red`, `dangerBg` and `inkDisabled`.
- The text takes the first of the web's two text shadows; Compose's `TextStyle` holds one.
- Left for later: the hover glow (`glow-shadow` on hover), the day theme's button colors, `Editor`, `BackgroundImage` and `Shimmer`.
- The flair has no default; the web's label flairs are internal to koala.
- Create a Galaxy does nothing on click until the foundry has a route.

## Progress

All steps done; `:compose` compiles.
