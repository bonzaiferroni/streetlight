# Oops Upgrade

The page for an address we cannot find says "We didn't find it :(" and nothing else. It should tell the visitor where they stand and give them a way on. Post-deploy, asked for by the navigator on 2026-12-24.

## At Hand

- `renderNotFound` in `servePages.kt` draws the page for a missing entity and an unknown address alike, with no heading.
- `Screen.Error` in `viewPortal.kt` repeats the words, for an unknown address reached with no served page to adopt.
- The page is sent with a 200 status, so a search engine may list it, and a link checker takes it for a good page.
- `renderActionReport` has an "Oops" of its own, for a failed action.
- On a location's subdomain, `Portal` takes an unknown address for the location's home.
- Reached from inside the site, a record since deleted shows a message for a moment and then a blank page: `RouteInflator` tells the user, then waits forever in `awaitCancellation`. Back to a missing event does the same. It should draw `oopsShell`. Seen on the walk of 2026-12-24.
- A stale link logs `no shell found` in the browser. It is harmless, and told in `docs/storyLog/the-honest-error.md`.

## Shape

- One shell, `oopsShell`, drawn by the server and by `Screen.Error`, so the words live in one place.
- Words that fit the case: a missing event may be over or taken down, a missing galaxy or streetlighter may have changed its name, and an unknown address may be mistyped.
- Ways on: Home, Galaxies, and for a missing event, the events near its place if we can tell.
- A way to report a broken link.
- A 404 status, after checking that the page and its scripts load the same with it.

## Questions

1. Should the server tell a deleted event from one that never was? **Recommendation:** no. "May be over or taken down" covers both, and says nothing about what was removed.
2. Should the report go through the existing feedback on the front desk? **Recommendation:** yes, with the address filled in.
