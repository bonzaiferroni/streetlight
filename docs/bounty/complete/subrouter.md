# Subrouter

A layout for a screen that holds many routes: a header of breadcrumbs, a menu panel when the screen is wide, and the content of the current route. Built first on the sandbox, with `SandboxRoute` as a sealed family of five routes, before `StarConfigRoute` and then `LocationConfigRoute` adopt it.

## Steps

1. 🍻 `SubRoute` in `koala.model`: a route that names its `parent`, and its `lineage` from the index down.
2. 🍻 `SandboxRoute` in `streetlight.model.ui`: a sealed interface sharing `screenKey`, its five routes, and `parseSandboxRoute`. One route takes a nullable id, as `OfferingRoute` will.
3. 🍻 `subrouter` in `koala.dom.layout`, its stylesheet in `koala.layout`, served with the other stylesheets.
4. 🍻 `viewSandbox` rebuilt on the subrouter.
5. ~~A view test of the subrouter on the sandbox routes.~~ Removed: the subrouter is a prototype, and prototype code gets no tests.
6. 🍻 Compile, run the suites, amend the documents.

## Decisions

- `SubRoute<R>` takes its own route family as a type parameter, so `parent` and `lineage()` return the family's type and the layout's `crumbLabel` and `content` take it without a cast.
- `subrouter` reads the current route from `Portal`, falling back to the index for a route of another type. An overload takes a `Tap<R>` for a caller that holds its own.
- The breadcrumbs open with the screen's `label`, linking to the index. On the index they read `label › index`, elsewhere `label › …parents › route`; only the current route is not a link. The separator is `›`.
- The menu marks with `aria-current="page"` the menu route the current one falls under, so an item marks `Items`.
- The panel shows from 960px, wider than the 600px step elsewhere, since it takes `--unit-32` beside the content. Narrower, the index route serves as the menu.
- `crumbLabel` defaults to the route's title. The username of the config index and an offering's title will come through it.
- `SandboxItemRoute` takes an `Int` id, so its paths read `/sandbox/items/2`; `null` reads `/sandbox/items/new`.
- Suites before the prototype tests were removed: model 20, server 120, web 27, all passed.

## Open Questions

- A crumb label that depends on loaded data, such as an offering's title, is read when the route changes; a label that arrives later needs the label to be a `Tap`. Decide when `StarConfigRoute` adopts it.
