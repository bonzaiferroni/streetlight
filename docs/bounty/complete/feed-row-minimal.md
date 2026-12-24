# Feed Row Minimal

Introduce `FeedRow` in compose with its `Minimal` variant, after Rustbeard's mockup (`~/Downloads/event_list_row_mockup.html`): a square thumbnail beside a column of top details, the title, and bottom details.

## Mockup

| Part | Mockup | Compose |
|---|---|---|
| Thumbnail | 80px square, 10px radius | `unit * 10` square, `unit` radius |
| Gap, thumbnail to text | 12px | `unit` |
| Row padding | 12px by 16px | `unit` |
| Between rows | 0.5px divider | A hairline divider |
| Top detail | 13px, weight 500, accent | Per `EntityDetail` color |
| Title | 16px, weight 500, line height 1.3, two lines then ellipsis | Same |
| Bottom detail | 13px, secondary, one line then ellipsis | Per `EntityDetail` color |
| Chevron | Trailing | Left out, no interaction yet |
| Flair badge | — | Next bounty |
| Description | — | Left out |

## Shape

| Part | Decision |
|---|---|
| `EntityDetail` | A color and a string |
| `Entity.topDetails`, `Entity.bottomDetails` | Extensions returning `List<EntityDetail>`, a `when` over every entity type |
| `FeedRow(entity, mode)` | `streetlight.compose.view`, branching on `FeedMode`; only `Minimal` exists now |
| `HomeView` | Lists `FeedRow`s in `Minimal` |

## Steps

1. `EntityDetail`, `topDetails`, `bottomDetails`.
2. `FeedMode` and `FeedRow` with `Minimal`.
3. `HomeView` uses it.
4. Compile compose.
5. Docs.

## Decisions

- `ThemeColor` is a compose enum of the web's entries plus `Ink` and `Muted`, resolved by `KoalaAppTheme.colorOf`. `EntityDetail`, `toThemeColor`, `topDetails` and `bottomDetails` are in `streetlight.compose.model.EntityUtility.kt`, the cousin of web's.
- Colors follow web's `toThemeColor` and `ThemeCss`: events `accent-fg`, locations `green-fg` (25% green), galaxies `sea-green-fg` (50% sea green), cities `yellow-fg`, media and stars `primary-fg`. `Muted` is the ink at `--opacity-high`.
- `KoalaTypography` translates `TypographyCss` at a 16sp rem, in Fira Sans (ExtraLight, Light, Regular, SemiBold, Bold from Google Fonts, OFL). `Bold` is semi-bold, as the web's `Bold` is 600. `heading6`'s uppercase has no `TextStyle` equivalent and is left out.
- The title is `heading5` semi-bold at a 1.15 line height, as the web's feed heading, on two lines per the mockup.
- Details are `small` on one line, joined by a muted dot. Their colors are set in an `AnnotatedString` in composition, so a theme transition recomposes them; one line of text per row, for 1.2 seconds.
- The row is 10 units tall, the web's `Row` height, which matches the mockup's 80px; the web's `Minimal` is 8.
- The thumbnail sits on its entity's color at 20%, so a row without an image keeps its shape.
- Rows are separated by a 1dp `outlineLow` line, after the mockup's divider.
- compose gains `components-resources` (Res in `streetlight.compose.resources`) and `kabinet` for date and number formats.

## Progress

- [x] Steps 1–4: compose compiles
- [x] Step 5: `compose.md`

## Open Questions

1. You described locations as sea green; web's `toThemeColor` gives them `ThemeColor.Location`, which is `--green-fg`, and gives galaxies sea green. I followed the code.
2. Sizes are a direct translation of the web's. `heading5` at 20.8sp is larger than the mockup's 16px title; a mobile scale is still to choose.
