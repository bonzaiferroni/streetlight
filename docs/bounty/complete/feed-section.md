# Feed Section

Bring the web's `feedSection` to compose: a heading in a filigree, the feed's type menu to its left and the `FeedMode` switch to its right, over the feed. The icons only track their selection for now. The tag filter, search, marks and the more button wait for later bounties.

## Web

| Part | Web |
|---|---|
| Heading | `heading2(source.type.heading, SectionHeadingMod)`: line height 1, no wrap, centered, `MoonShadowText` |
| Filigree | The heading centered between two `hr` rules: flex, at most 16 units, 2px tall, `OpacityHalf`, `ParticleRay`, the left one flipped |
| `ParticleRay` | Two `currentColor` gradients across the rule, drifting from -100% to 100% over 4s and 2s plus a random seed, after 2s plus the seed |
| Type menu | One icon per type of the feed's context, `SmallIconHeight`, the shown type in `PrimaryFg`; a row 12 units wide at `OpacityHigh` |
| Mode switch | One icon per `FeedMode`, the chosen one in `--primary-fg`; 12 units wide, aligned to the end, at `OpacityHigh` |
| Feed | `layoutFeed`: the rows with `Gap2Px` and `MoonShadow`; `emptyFeed` in place of none: the binoculars animated over "Nothing to show!" |

## Shape

| Part | Decision |
|---|---|
| `filigree()` | A modifier on the content: a layout node that centers it in the width it is given and draws the rules beside it, a draw node for the rules and their rays, and a frame clock of its own. In `MagicModifiers.kt`, beside the particle ray it draws |
| `feedSection` | A `LazyListScope` extension, so the section adds its heading and rows to the list it is shown in, as `items` does |
| Selection | `FeedMode` is app-wide, held by `AppSettings`, a Koin single, as the web holds it on the root. The feed type is the page's, held by `HomeModel`. The section binds to each as a `MutableTap` |
| `FeedMode` | Gains `Row` and `Grid`, which draw as `Minimal` until they are built |
| Heading style | `heading2` with a line height of 1, one line, centered, and a shadow of the paper as `MoonShadowText` |

## Steps

1. `opacityHigh()`; `filigree()`.
2. `FeedMode` entries; `FeedType.heading`, `FeedType.toSvg()`, `FeedMode.toSvg()`.
3. `AppSettings`; `HomeModel` holds the feed and its type.
4. `feedSection` with its header and the empty feed.
5. `HomeView` uses it.
6. Compile compose.
7. Docs.

## Decisions

- `filigree()` is one modifier on the heading, as you wanted for web: it measures the content loose, takes the width it is given, centers the content and draws the rules a unit beside it. Each rule has its own random seed, as each web rule sets its own.
- The rules draw in the ink. The web's `hr` shows its own faint line under the rays; here it is the ink at 35%, and the whole rule sits at the web's `OpacityHalf`.
- The web's `MoonDropShadow` on the rules is left out, a paper-colored shadow too faint to carry at this size.
- The heading shows the type of the feed shown, and the type menu marks the type chosen. Until choosing a type reads its feed, the two can differ.
- `opacityHigh()` joins `opacityLow()`, both one node over the theme's levels.
- `MoonShadowText` is a `TextStyle` shadow of the paper, 2dp down with an 8dp blur; Compose takes one text shadow where the web layers two.
- The switch icons are `clickable`, with Foundation's default indication.
- The feed's own `MoonShadow` is left out: a lazy list has no element around its rows to cast it.

## Progress

- [x] Steps 1–6: compose compiles
- [x] Step 7: `compose.md`

## Open Questions

1. The more button, tag filter, search and marks wait for their bounties, as planned.
