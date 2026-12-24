# Tabs

Long bounty: introduce `Tabs` in compose, after the web's `tabs`.

## Decisions

- `Tabs(modifier, initialTab) { tab(label, icon) { … } }` in `streetlight.compose.view`, the lambda on a `TabScope`, as koala's `TabScope.tab`.
- The header is a `FlowRow` on the void background with the mid outline and the web's `24px 24px 12px 12px` corners; each button takes an even share of the width, at least 100dp, as the web's `flex: 1 0 100px`, wrapping when narrower.
- A button is in the scheme color, small and uppercase, its icon at high opacity; hovered it takes the primary at 10%, chosen at 40%. The web's glow on the chosen tab waits.
- The viewport is an `AnimatedContent`: the new tab slides 20dp in from its button's side and fades in as the old slides 20dp out the other way and fades, over a magic interval, and the height eases between them.
- The chosen tab is `rememberSaveable`; the web's `storageKey` and `paramKey` wait for a need.
- `KoalaColors` gained `voidBg`, the web's `--void-bg`.
- `EventView` uses the new tabs; a galaxy's `TabsBlock` still adds nothing, as its tabs may hold a feed, which cannot nest in the page's lazy grid as it is.

## Progress

All done; `:compose` compiles.
