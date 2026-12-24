# Feed Filters

Long bounty: introduce popover menus, the tag filter and search, in compose.

## Shape

- `Popover`: a `Popup` anchored to its parent, placed by a position provider that puts it below the anchor when it fits, above when only that fits, and otherwise on the roomier side, clamped inside the window. It dismisses on an outside click.
- The filter state lives in `HomeModel` as plain taps, `tagState` and `searchState`; the model reads the feed again when either changes, search after a pause. No DOM attributes or global functions stand between them, as the web's must.
- `TagFilter`: the label icon and the tag, or a prompt, opening the event tag menu in a `Popover`, and a clear button while a tag is set.
- `EventTagMenu`: the categories on a rail beside the tags of the chosen one, each tag a button, the chosen one in the primary style.
- `SearchField`: a pill holding the search icon and a text field, with a clear button while it holds text.
- `feedSection` shows the filters under the heading for a type that `isSearched`, the tag filter only for events.

## Steps

1. `Popover`.
2. `HomeModel`: tag and search, and the read on change.
3. `SearchField`.
4. `TagFilter` and `EventTagMenu`.
5. `feedSection` and `HomeView`.
6. Docs.

## Decisions

- The popover card is the heavy card with a three-unit radius, the mid outline and the moon's shadow; compose has no backdrop blur to match the web's.
- The popover opens without the web's scale-in.
- `isSearched` is copied into compose's `FeedUtility.kt` beside `heading` and `toSvg`, as the web's sits beside its `feedSection`.
- A failed filtered read keeps the feed shown; the problem state would replace the whole view, and compose has no toaster yet.
- The chosen category is remembered while the tag filter is composed, where the web keeps it in a global store.
- The search stays open on every width; collapsing it to an icon on a compact window is left for later.
- `KoalaColors` gained `primaryBg`, the web's `--primary-bg`, for the chosen category.

## Progress

All steps done; `:compose` main and test sources compile.
