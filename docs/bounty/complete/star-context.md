# Star Context

Pass the signed-in `Star` as a context parameter. `starGate` and `starRouteBlock` provide it; views beneath them take `context(star: Star)` rather than a `star` argument.

## Steps

1. 🍻 `starGate`, `starRouteBlock`, `viewStarConfig` (navigator).
2. 🍻 Convert the callers: `viewProfileConfig`, `viewStarDash`, `viewLocationUpdater`, `viewEventUpdater`, `viewEventScout`, `viewLocationScout`, `viewInbox`, `viewCityConfig`, `wireStarHelm`, and the private parts beneath them.
3. 🍻 Amend `streetlight.web.view.md`, which says a view takes no context parameter.
4. 🍻 Compile `web`. No tests reach these views.

## Decisions

- A view model constructor that takes a star (`Inbox`) keeps it as an argument; the context reaches it from the view.
- A view that took `star` without reading it (`viewLocationUpdater`, `viewEventUpdater`) still declares the context, so it stays callable only behind the gate.
- A callable reference to a function with context parameters is unsupported, so `launchEffect(::viewLocationUpdater)` names its effect with the string `"viewLocationUpdater"`.

## Open Questions

- Whether the next stage gives the same treatment to view models passed down a view's parts (`Inbox` to `chatList`), as `starConfigTabs` began with `AccountEditor`.
