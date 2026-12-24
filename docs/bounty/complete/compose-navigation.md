# Compose Navigation

Give `compose` a navigation layer on Navigation 3, with a view model per back stack entry whose state is published as `Tap`s.

## Shape

| Part | Decision |
|---|---|
| Routes | `AppRoute`, a `@Serializable sealed interface` extending `NavKey`, in `streetlight.compose.model`. koala's former `AppRoute` is now `WebRoute` |
| Back stack | `Portal`, app-wide, owns the `NavBackStack` |
| Display | `NavDisplay` in `streetlight.compose.view`, with the saveable state and view model store decorators |
| View models | `ViewModel` subclasses in `streetlight.compose.model`, built in the route's entry with `viewModel { }`, holding one `Store` and exposing lenses |
| Taps in Compose | `Tap.collectAsState()`, an extension over `flow.collectAsState(now)`. `Tap` does not implement `StateFlow` |

## Steps

1. Catalog: `navigation3-ui`, `lifecycle-viewmodel-navigation3`. Bump `androidx-lifecycle` to 2.11.0 (shared only with `app` and `pondui`, both in the hold).
2. `compose` build: serialization plugin, the new dependencies, `kampfire`.
3. `Tap.collectAsState()`.
4. `AppRoute` with two routes, `Portal`, and the `NavDisplay` host.
5. A view model on one route, to prove the entry scoping.
6. Compile and run.
7. Docs.

## Decisions

- The back stack is a typed `NavBackStack<AppRoute>`, kept with `rememberSerializable` and `NavBackStackSerializer(AppRoute.serializer())`. The sealed serializer needs no polymorphic `SerializersModule`, which `rememberNavBackStack` requires.
- `Portal` is a plain class built by `rememberPortal`, not a `ViewModel`, since the back stack is Compose saved state.
- Views take `Portal` and their view model as context parameters. Compose's compiler accepts them on `@Composable` functions with no flag.
- Routes are top-level `FooRoute` objects implementing `AppRoute`, matching the web's naming.
- Views are `FooView`, Compose's PascalCase, rather than the web's `viewFoo`.
- Desktop provides a `ViewModelStoreOwner` for the window, so the view model decorator needs no setup.
- `Navigator` and `AppDisplay` renamed to `Portal` and `AppPortal`, matching web's `Portal` and `viewPortal`.
- Placeholder content: `HomeRoute` links to `EventFeedRoute`, whose `EventFeed` model publishes an empty event list.

## Progress

- [x] Steps 1–5
- [x] Step 6: compiles, and on desktop Home → Events → Back runs with no exceptions
- [x] Step 7: `docs/packages/compose.md`

## Open Questions

1. Resolved: koala's `AppRoute` renamed to `WebRoute`.
2. No system back on desktop. `NavDisplay`'s `onBack` is wired to `Portal.back`, but whether desktop binds any key to it is untested. Recommend testing Escape, and binding Alt+Left if needed.
