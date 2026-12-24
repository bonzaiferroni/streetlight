# Model Context

Pass view models, and other values that are the context of a view, as context parameters. A view or part that declares UI from a model takes `context(model: FooEditor)`; the model enters context through a `context(model) { }` block where it is built or reached.

## Steps

1. 🍻 Survey every function in `web` taking a type from `streetlight.web.model`.
2. 🍻 Move the model parameters into `context(...)`, keeping their names.
3. 🍻 Drop the model arguments at call sites already in that context, and add context blocks where the model is built or reached through another (`model.imageEditor`, `model.designer.theme`).
4. 🍻 Amend `streetlight.web.view.md`.
5. 🍻 Compile `web`. No tests reach these views.
6. 🍻 Replace each `with` that only provides context with `context`, including `starGate`, `viewStarConfig` and the selling tab. A `with` that reads its receiver's members (`viewApp`, `viewPortal`, `CommentView`, `viewTalkLog`, the marker configurers) stays.

## Decisions

- `CredentialStore` holds the sign-in form's state, so it is a model and enters context. `SessionClient` is a service, but it is passed unchanged through the sign-in forms, so it enters context beside it.
- `GeoCameraController` in `earthUnboundedOverlay` is the map the overlay runs in, so it enters context beside `Earth`.
- A context block wraps only the calls that need it. The widest wrap a `lazyTabs` or `column` of forms (`viewGalaxyConfig`, `viewGalaxyFoundry`, `wireSignInDialog`), checked for members of the model that would shadow the calls inside.
- `launchEffect(ViewScope::earthUnboundedOverlay)` names its effect with a string, as `viewLocationUpdater` does.
- `viewMediaConfig` takes its `MediaEditor` from the route by context, as `viewStarConfig` takes `AccountEditor`. Views that build their own model keep building it and open the context block inside.
- A value enters context through the stdlib `context(value) { }`, so its members never shadow the calls in the block.

## Open Questions

- `TalkLog` (`streetlight.web.io`) holds UI state and is passed to `viewTalkLog`, `buildTree`, `growTree` and `updateComment`, but references `CommentView`, so it is left as an argument.
