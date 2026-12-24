# Galaxy and Event Views

Long bounty: create `GalaxyView` and `EventView` in compose, following the patterns of `HomeView`.

## Shape

- Routes: `GalaxyRoute(slug)` and `EventRoute(slug)` in `AppRoute`, each an `entry` in `AppPortal` with its view model built from the route's slug.
- Reaching them: a galaxy card and a feed row of a galaxy or an event open its route through the `Portal`; the logo in the header returns home.
- A view's page theme: each view sets the `ThemeHost` theme of its content, the home view none.
- `GalaxyModel`: reads `GalaxyContent` by slug, holding the galaxy and a `FeedModel` of its feed.
- `GalaxyView`: the header and the galaxy's page layout, block by block, as the web's `renderLayout`; the blocks with a clear path now (header, posts, events, map, heading, text, image), the rest left for their own bounty.
- `EntityHeader`: the web's `pageHeader` card, the header type every galaxy has by default; `Hero` and `Marquee` show as the card for now.
- `EventModel`: reads the `EventLocation` by slug.
- `EventView`: the header with the time, cost and host, then the location and comments in tabs, the comments coming soon as on the web.

## Steps

1. Routes, `AppPortal` entries, and the view models in `appModule`.
2. Navigation from the galaxy card, the feed rows and the header.
3. Page themes.
4. `EntityHeader`.
5. `GalaxyModel` and `GalaxyView`.
6. `Tabs`, `MapWindow` at a point.
7. `EventModel` and `EventView`.
8. Docs.

## Decisions

- Navigation is the `Portal` as a context parameter, opened from `pointerClick`, a new modifier, the web's `Clickable`: the whole feed row opens its entity's page, a galaxy card its galaxy's, and the logo returns home with the new `Portal.home()`.
- `Entity.toRoute()` in compose names the galaxy and event pages; every other entity opens nothing yet.
- `PageThemeEffect` sets the `ThemeHost` theme while a view is shown; the home and event views show the default, a galaxy its design's theme.
- `GalaxyView` lays out the header, posts, events, map, heading, text and image blocks; comments, skills, rich text, galleries, tabs and columns add nothing yet. Hero and marquee headers show as the card.
- The galaxy header's menus, galaxies and Create Post, do nothing yet, as on the home view.
- `EntityHeader` shows the description; the web header's links and buttons (the star toggle) wait.
- `EventView` scrolls as one column, its comments tab "coming soon" as on the web.
- `MapWindow` takes an optional `center`, looking over it at zoom 15.

## Progress

All steps done; `:compose` main and test sources compile.
