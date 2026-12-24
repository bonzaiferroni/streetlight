# Home Content

Long bounty: add the rest of `homeShell`'s content to `HomeView`, leaving out the feed section's extra controls and the footer's lottie.

## Shape

- `HomeModel` keeps the `galaxies` of `HomeContent`, read with the feed.
- Between the map and the feed: the galaxies, each a small galaxy card, beside the connect picker, each under a noted heading in a filigree. Side by side from the web's 600px container width, stacked below it.
- After the feed: the footer, its prayer and its links, without the lottie.

## Steps

1. `HomeModel`: galaxies.
2. `NotedHeading`.
3. `SmallGalaxyCard`.
4. `ConnectPicker`.
5. The leading section in `HomeView`.
6. `AppFooter`.
7. Docs.

## Decisions

- Links to pages compose has no route for are unlinked: the galaxy cards, the connect picker's quadrants, the footer's site links. The footer's GitHub link opens in the browser.
- The Create a Galaxy button waits for a buttons bounty.
- The galaxy card leaves out the web cell grid's buttons (the star toggle).
- The connect picker has no lit quadrant; the web lights the one of an ancestor's onboard type, which the home page never sets.
- `OnboardType.svg` and the footer's prayers and site links are copied from the web's, private to their compose files.
- `LeadingSection` and `NotedHeading` are private in `HomeView.kt`, beside their one caller.

## Progress

All steps done; `:compose` main and test sources compile.
