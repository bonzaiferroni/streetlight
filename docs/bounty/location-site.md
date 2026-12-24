# Location App

A location with a subdomain is served at `foo.streetlight.ing` as its own web app, the LocationApp: the location's content and its events, with no site menu, star helm, helm bar or app footer, and no sign-in. It is built from the platform's parts but is not part of the Streetlight app.

## Current Shape

| Part | Today | Fit |
|---|---|---|
| `serveSubdomains` | `GET /` on a subdomain host calls `renderLocation`, the full `appPage` with `locationShell` and `web.js` | Keep the route, render a new page |
| Other paths on a subdomain host | Fall through to `servePages`, the full app on the subdomain host | Wants a rule |
| Standalone compilations (`standalones.txt`, `10-standalone.js`) | Each name gets a compilation associated with `main` and its own webpack entry and runtime | The LocationApp's entry |
| `JsBundle` | Fixed fields `web`, `koala`, `passwordReset` | Gains `locationApp` |
| `appPage` / `appBody` | Head with map support, body with `siteMenuSidebar`, star panel, `appOverlay` (helm bar, route dock), toaster, `web.js` | LocationApp gets its own page and body |
| `locationShell`, `eventShell` | Both wrap their content in `mainBody` (`appHeader` + `appFooter`) | LocationApp needs shells without them |
| `renderLayout` | The location's layout, header included as a `HeaderBlock` | Reused as is |
| `viewApp` | Koin `appModule`, `readUser`, `mountRootView` on `PortalMount`, `viewPortal` and every `wire*` | LocationApp gets `viewLocationApp` |
| `appModule` | Every service of the app | LocationApp gets `locationAppModule` |
| `viewPortal` | Switches on `Screen.toAppSection()`, sets `RouteView.activeScope` | LocationApp gets `viewLocationPortal`; it also sets `RouteView.activeScope`, which the feed functions read |
| `Portal` | Parses routes against a list of `AppScreen`, so screens of two enums can share one list. Called `preventDefault` on every same-host link before parsing it | Fixed: a link it cannot parse is left to the browser |
| `AppContentFetcher` | `when` over every app route | LocationApp gets `LocationAppFetcher` |
| `appGlobalFunctions` | Star toggles, mark updates, feed sort/more/search, tag clear, entity dialog | LocationApp takes the feed functions and the entity dialog |

### Links Reachable from the LocationApp

| Source | Link |
|---|---|
| Event feed row heading, entity dialog heading | The event's `url` when it has one (another site), `/e/{slug}` otherwise |
| Event feed row image | Opens the entity dialog, no link |
| Event cells in a location feed | Cost links its purchase `url`; the location cell is left out under `FeedContext.Location` |
| Event feed row buttons | The star toggle, which needs sign-in |
| `eventShell` | No app links; `starCell` has none |

## Shape

### Model, `streetlight.model.ui`

- `LocationAppScreen`, an `AppScreen` enum, with `Home` at `/` and a shell.
- `LocationAppRoute`, the route of `LocationAppScreen.Home`.
- The LocationApp's screen list is `LocationAppScreen.entries + Screen.Event`, so `/e/{slug}` parses to the app's `EventRoute`.

### Web, commonMain

- `streetlight.web.page`: `locationAppPage(title, screen, resource, theme, block)`, a head like `appPage`'s and a body holding the portal mount, the shell mount, the work signal, the toaster, and the `locationApp` bundle.
- `streetlight.web.shell`: `locationAppShell(content)`, `renderLayout(content)` in a body column with no header or footer, `Attribute.RoutePath` set to `LocationAppRoute`, then the island.

### Web, `streetlight.web.subApp` in jsMain

- `viewLocationApp`: Koin with `locationAppModule`, `mountRootView(KoalaBody.PortalMount)`, `viewLocationPortal()`, `wireToaster()`, `wireEntityDialog()`, the feed and entity dialog global functions, the work signal hidden.
- `viewLocationPortal`: `flowBlock` on `portal.screenState`, a `when` over the screen. `LocationAppScreen.Home` reads the island with `routeBlock` and adopts `locationAppShell`, applying the theme.
- `locationAppModule`: scope, `FetchClient`, `ApiClient`, `DataCache`, `Toaster`, `Portal`, `LocationAppFetcher`, `RouteInflator`, `GeoCamera`, `GeoMap`.
- `LocationAppFetcher`: the content of `LocationAppRoute` from `Api.Locations.ReadSubdomainContent`, by the subdomain of the page's host.

### Web, standalone `locationApp`

- `standalones.txt` gains `locationApp`; `src/jsStandalone/locationApp/kotlin` holds only `main()`, which calls `viewLocationApp()`.

### Server

- `ServerBundle.locationApp`.
- `serveSubdomains`: `GET /` renders `locationAppPage` with `locationAppShell`.

## Steps

1. 🍻 `Portal` leaves a link it cannot parse to the browser.
2. 🍻 `LocationAppScreen`, `LocationAppRoute`.
3. 🍻 `locationAppShell`, `locationAppPage`.
4. 🍻 `JsBundle.locationApp`, `ServerBundle.locationApp`, `standalones.txt`.
5. 🍻 `serveSubdomains` renders `locationAppPage`.
6. 🍻 `streetlight.web.subApp`: `viewLocationApp`, `viewLocationPortal`, `locationAppModule`, `LocationAppFetcher`; standalone `main()`.
7. 🍻 Compile `server` and `web`, dev webpack, record bundle sizes.
8. 🍻 Event route: `eventBody` extracted, `locationAppEventShell`, the portal's `Screen.Event` branch, the fetcher's `EventRoute`, the subdomain's event route and redirects.
9. 🍻 Documentation, for steps 1 to 7: `web.md`, `streetlight.web.page.md`, `streetlight.web.shell.md`, a new `streetlight.web.subApp.md`, `streetlight.server.routes.md`, `koala.model.md`.

## Decisions

- No sign-in on a LocationApp.
- The LocationApp is a standalone compilation, not a lazy chunk of `web.js`. It shares no runtime with the app.
- Its views live in `jsMain` under `streetlight.web.subApp`, reachable by tests; the standalone source set holds only `main()`.
- Names follow `LocationApp…`, in the family of the base app.
- `LocationAppScreen.portalScreens` is `entries + Screen.Event`. Screen ids of `LocationAppScreen` are prefixed `location-app-`, so `Home` does not match the app's `home` in a stylesheet.
- `Api.Locations.ReadSubdomainContent` is the content endpoint of `LocationAppRoute`, served in `serveSubdomains` from the unused `readLocationContentBySubdomain`, with no identity. The fetcher reads the subdomain from the host, so the content of the home is reachable when the app loads on an event.
- `locationAppShell` sets no `Attribute.RoutePath`; `/` parses to `LocationAppRoute`.
- `locationAppPage` reuses the `AppBody` viewport, panel grid and content panel, so the content column sizes as the app's does. It has no overlay, so no work signal.
- Events stay on the subdomain: the LocationApp handles `/e/{slug}` itself.
- `Portal` calls `preventDefault` only for a link whose route it parses. Any other same-host link loads from the server.

## Answered

1. `eventShell`'s content is `eventBody(event)` in `streetlight.web.layout`, called by `eventShell` in `mainBody` and by `locationAppEventShell` without it.
2. A subdomain serves `/` and `/e/{slug}` for an event at its location. Every other path, and an event elsewhere, redirects to the same path on the base host. The redirect is scheme-relative, `//` plus the `Host` header without its first label, plus the request's uri, so it holds in dev and behind a proxy without forwarded headers. It is temporary, since the LocationApp may take on more screens.
3. No work: `cellGrid` renders no buttons (the block is commented out), so no star toggle shows in a feed row, a page header or the entity dialog.

## Progress

1. `Portal`'s click handler parses the link before it calls `preventDefault`. A popstate to a path it cannot parse still returns quietly.
2. Steps 2 to 6 written; `web` (js, `locationApp`, test), and `server` compile. Dev and production webpack build.
3. Bundle sizes, production: `web.js` 2.90MB, `locationApp.js` 1.65MB, `passwordReset.js` 327KB. Dev: 33.1MB, 29.3MB, 19.5MB.

4. Event route written; `web` (js, `locationApp`, jvm, test) and `server` compile.

## Reefs

- Route precedence was read from Ktor 3.5.1's `RoutingResolveContext`, which compares the qualities of the matched selectors pair by pair, then their count: a subdomain route beats the `servePages` route of its path. A subdomain `{...}` was dropped once it was found to win over `staticFiles("/www")`, redirecting icons cross-origin, where the CORS plugin refused them. An unknown path on a subdomain gets the app's not-found page.
- The entity dialog shows an event's cells without the feed's context, so its location cell links `/l/{slug}`, which redirects to the base app.
- The LocationApp's event page has no link home; the browser's back is the way.
- `locationApp.js` is over half of `web.js` in production. Not yet looked into which parts of `jsMain` it reaches.
