# Kotlin Coloring

Color is moving from ThemeCss into Kotlin utilities, one branch at a time. This log holds where we stand after 2026-12-01 and where we've talked about going. The exact discussion is in `theme-theory.md`.

## Where we are

### Utilities (`koala/modifier/ThemeColor.kt`)

- `ThemeColor(name)` is a theme color held in `--name` as an RGB triplet. `ThemeColors` holds Magenta, Cyan, Gold and SeaGreen.
- `ThemeVar(name)` is a whole color held in `--name`, read through `.color`. `ThemeVars` holds CardBg, PaintLightness and PaintChroma.
- `Rgba(ThemeColor, alpha)`.
- `Oklch` comes in three overloads:
  - `(ThemeColor, lightness: Double)` and `(ThemeColor, lightness: ThemeVar)`: relative color syntax that keeps the color's chroma and hue. Unused, kept on purpose.
  - `(lightness: ThemeVar, chroma: ThemeVar, hue)`: used by Pigment.
- `ColorMix(Color, percent: Int, Color)`, in srgb.
- `Css.BackgroundColorProto = Property<Color>`, which replaces `BackgroundColor` once proven.
- The value type is `kotlinx.css.Color`. Avoid its `withAlpha`, `lighten` and `blend`, which break on `var()` values.

### Pigment and paint

- `Pigment(hue)` in `koala/modifier/Pigment.kt` holds five hues 72° apart: Coral 20, Gold 92, Green 164, Blue 236 and Violet 308.
- `Pigment.paint` is `oklch(var(--paint-lightness) var(--paint-chroma) hue)`.
- The theme vars:
  - `--paint-lightness`: `.48` at night, `.82` by day.
  - `--paint-chroma`: `.07` in both themes.
  - `--paint-ink`: white (`Koala.ink`) at night, the day ink (`paper * 2`) by day.
- `TrackType.pigment` maps Chords to Gold, Melody to Blue, Lyrics to Coral and Drums to Green. `TrackType.color: Palette` stays for now.
- `surfaceOf(pigment, share = 100)` is the prototype in `musicOverview.kt`, marked td:
  - it fills with `ColorMix(paint, share, transparent)`
  - it sets `--ink`, `--ink-fg` and `color` from `--paint-ink` inline
  - the overview pass cells and the track head rows use it at full share, and the notation rows at 50
- Equal lightness lets one ink per theme hold text on every paint, which is a real benefit with a lot of content.

### Zen

- `ZenBg` now carries `box-shadow: var(--ink-moon-shadow)`. That's the moon shadow built on ink at `.025` in two layers: a glow at night and a shadow by day. It shows without the lights.
- Ruled out:
  - a paper lightness shift in oklch, even stepped up
  - `backdrop-filter: saturate`, which brings a containing block, a stacking context and a backdrop root
  - a 1px inset edge light, which reads as a border
  - ink mixed into the fill, which gives a drab gray
  - a paper shadow
- The root cause: zen is paper over a paper body, so without lights it can't differ.
- Not yet touched: the topSection bleed (`rgba(var(--paper), .4)`, card-like) and the plain `Zen` class on the notation strip.

## The framing

- **Roles:** foreground and background. A surface sets its roles for its subtree, and CSS reads the role (`--fg`, `--bg`), not a specific color.
- **Materials:** ink, paper and light are specific colors. A surface pairs a background with a foreground: paper with ink, a backlit panel with light, and others later.
- **Material:** a possible type for the surface, a name borrowed from Unity. Adopt it only when it solves a real problem.
  - The candidates already present are Card (paper and ink), Button and Paint, plus the flavors PrimaryCard and colorScheme. colorScheme alters the foreground and could become a property on Material.
  - Not every use needs a Material. Form headings take the system color directly.
- **Paint:** its role is to communicate type.
  - It must look bright and balanced in both themes, and hold text with clarity.
  - It's built by formula: one lightness and one chroma per theme, with the hues spaced evenly.
- **Semantic colors:**
  - system: fixed across user themes
  - primary: the most common color, distinct from ink
  - accent: permanent change, and guiding forward
  - secondary: going back, perhaps renamed revert
  - valid
  - caution
  - error
  - danger
  - Further, less developed colors are in ThemeCss.
- **Palette vs Pigment:** buttons keep drawing on `Palette`, the hand-tuned koala colors. Coupling them to Pigment waits for proper focus.
  - In oklch, magenta (h 9) and cyan (h 203) are nearly complementary.
  - Three of the four Palette colors share a lightness and chroma, and magenta's chroma is nearly double theirs.
  - Cyan and sea green sit only 34° apart.

## Accessibility

- Type distinction should serve everyone. Never let color carry type alone (WCAG 1.4.1): keep the names and icons.
- Vary lightness per pigment to hold distinction, as Okabe–Ito and Paul Tol do.
- In simulation, coral and green merge under deuteranopia, so green likely wants a lightness offset.
- Don't narrow the hue band. That costs everyone distinction.

## Where we're headed

1. A per-pigment lightness offset, first for green, to help colorblind eyes.
2. Name the vars (`--paint-*`, `--ink-moon-shadow`) once the presentation settles.
3. Raise `surfaceOf` into koala, and reshape it to set the `--fg`/`--bg` roles rather than overriding `--ink`.
4. Rethink the notation rows' half opacity.
5. Reconcile with `KoalaTheme`:
   - `Palette(rgb, fg, bg, color)` overlaps ThemeColor and Pigment
   - the theme defaults could eventually draw their initial values from these types
   - decide whether Palette becomes a Material, a Material draws from it, or Pigment absorbs it
6. Migrate ThemeCss and the `*Bg` classes to the utilities one branch at a time, then rename `BackgroundColorProto` to replace `BackgroundColor`.
7. Decide whether the Material type earns its place.
