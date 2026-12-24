# Scheme Bg

Long bounty: introduce `schemeBg()` in compose and apply it to the invocations of `CellGrid`.

## Shape

- The scheme color is a context, as the web's `--color-scheme`: a `LocalSchemeColor` holding a `SchemeColor`, defaulting to `Ink`, provided by `FeedRow` from the entity.
- `schemeBg()` reads it in draw, resolves it with `colorOf`, and paints the web's `SchemeBg`: a circle at the center, `farthest-side`, from 25% scheme over paper to 15%, its midpoint at 70%.

## Steps

1. Rename compose `ThemeColor` to `SchemeColor`, `toThemeColor` to `toSchemeColor`. The web's `ThemeColor` stays for now.
2. `LocalSchemeColor` beside `LocalKoalaAppTheme`.
3. `FeedRow` provides the entity's scheme color.
4. `schemeBg()` in `DisplayModifiers.kt`.
5. `FeedRowMod.Cells` takes `schemeBg()` in place of `shineBg()`.
6. Docs.

## Decisions

- `LocalSchemeColor` is a `staticCompositionLocalOf`, as `LocalKoalaAppTheme`; a row's scheme changes only with its entity, which recomposes the row anyway.
- The color hint is traced with 9 stops along its curve, `t^(ln 0.5 / ln 0.7)`, mixing in sRGB as the web does.
- The mixes live as private constants in `DisplayModifiers.kt`, as the web keeps them in the `SchemeBg` rule.

## Progress

All steps done; `:compose` main and test sources compile.
