# Feed Row Variant

Add the `Row` variant of `FeedRow`, with a reworked cell grid and the description rendered from markdown. Also quiet `Minimal`'s bottom details.

## Web

| Part | Web |
|---|---|
| Layout | Thumbnail, text and badge in a row, cells below; from 960px one row with the cells as its right half |
| Thumbnail | 10 units square, `--outline-low` border, a unit's radius, cover fit |
| Text | Clipped at the row height, inset half a unit top and bottom; text reaching the clip fades over its last rem |
| Title | `heading5`, `Bold`, line height 1.15, one line |
| Summary | The entity's `body` as markdown, `TextSmall`, `OpacityHigh`, line height 1.15, 2px below the title; its headings at its size, a step heavier; blocks close |
| Badge | The flair, as tall as the row |
| Cells | `cellGrid`: cells 2px apart, each 5 units tall on `CardBg`, a unit of padding, the icon in the cell's color before small centered text; the grid rounded two units, outlined, with `MoonShadow`; columns of at least 128px, the last cell growing |

## Shape

| Part | Decision |
|---|---|
| Markdown | koala's parser (`markdownBlocksOf`) as is. A compose renderer, `streetlight.compose.markdown`, turns blocks into one `AnnotatedString`: the cousin of `renderMarkdownBlocks` |
| `EntityDetail` | Gains `svg`; its `text` is nullable. An entity type always gives the same details, a missing value as `null` |
| Cells | `CellGrid` lays out the top details and the bottom details: all on one line when each cell gets at least 128dp, otherwise the top line over the bottom. The cells of a line share its width evenly. A `null` value shows its icon at low opacity and no text |
| Row layout | A `Layout` that puts the cells beside the main part as its right half from 960dp, and below it otherwise. Each decides in measure, so no subcomposition |
| Text clip | `fadeClip(units)`: clips its content at a height and fades the last stretch, as the web's mask with fixed stops: only text that reaches the clip fades |
| Minimal | Bottom details in the ink at `opacityHigh()`, the description's dimming; `null` details are left out |

## Steps

1. `EntityDetail` with `svg` and nullable text; the details per type.
2. Minimal's bottom line.
3. Markdown renderer.
4. `cardBg()`, `fadeClip()`.
5. `CellGrid`.
6. `RowFeedRow` and its layout.
7. Compile compose.
8. Docs.

## Decisions

- No parser was written: koala's `markdownBlocksOf` is pure Kotlin in `commonMain` and reaches compose through `model`. The work was the renderer.
- The details per type, each always given: events (and their posts) Calendar date and Clock time above, MapPin location and Ticket cost below (a plain event: Ticket cost and Label tag); event groups the same with an event count; locations their MapPin category, then City and event count; cities Map state, then MapPin and Calendar counts; galaxies Planet tagline, then the counts; media Quote subtitle, then the User; stars Star tagline, then the User; offerings a Coin price; skills Award level, then Calendar year; custom entities a Tag sublabel.
- A cell's icon takes the detail's color and its text the ink, as the web's cell sets its color scheme on the icon.
- `fadeClip()` fades over two units, the web's 1rem, ending half a unit above the clip, the web's `--text-inset`, in an offscreen layer.
- The grid's outline is drawn inside its edge, as the web's `Outline` with its `outline-offset: -2px`.
- The Row variant follows the web's padding: a unit above and below, a line at the sides.
- The title is the web's `heading5` semi-bold, one line; Minimal moved to `regular`, so this may want the same look on narrow windows.
- Links in the description are colored in `primaryFg` and not yet followed.

## Progress

- [x] Steps 1–7: compose compiles
- [x] Step 8: `compose.md`

## Open Questions

1. Nothing was rendered or run. The Row layout and cell grid are the parts most worth a look on a wide and a narrow window.
