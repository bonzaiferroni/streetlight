# Feed Grid

Add the `Grid` variant of `FeedRow`, laid out in columns as the web's grid.

## Web

| Part | Web |
|---|---|
| Feed | Columns of at least 300px filling the row, 2px apart |
| Entry | No padding but a unit below; the image across the top at 3:2, contained over its backdrop; then text and badge, inset a unit at the sides; then the cells, inset alike; parts a unit apart |
| Text | Clipped at the row height with no inset, fading as in `Row` |

## Shape

| Part | Decision |
|---|---|
| Feed | `HomeView`'s list becomes a `LazyVerticalGrid` of `GridCells.Adaptive(300.dp)`, a line apart both ways. The map's spacer and the section's heading span the row |
| `feedSection` | A `LazyGridScope` extension. It takes the feed mode as a value, so a change of mode lays the feed out again; in `Grid` an entry takes one column, otherwise the row |
| Image | The image's `medium` variant, the thumbnail being too small across a column |

## Steps

1. `GridFeedRow`.
2. `feedSection` on `LazyGridScope`.
3. `HomeView` on `LazyVerticalGrid`.
4. Compile compose.
5. Docs.

## Decisions

- The map's spacer item spans the grid's row, and the map reads its scroll from the `LazyGridState`, as it did from the list's.
- `Row` and `Grid` share `EntityText`, the title over the description; `Thumbnail` takes the image and its scaling, so the grid can show the `medium` variant whole.
- A grid entry's text and badge row is always the badge's 10 units, so entries in a line differ only by their cells: one line of cells for an entity with few details, two for most.
- A shorter entry in a line is not stretched to the line's height, as the web's grid stretches its items: a lazy grid measures each item alone. With the text row fixed, it shows only where the cells differ.

## Progress

- [x] Steps 1–4: compose compiles
- [x] Step 5: `compose.md`

## Open Questions

1. Not run. Worth a look across a window wide enough for two or three columns.
