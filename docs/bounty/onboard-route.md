# Onboard Route

`OnboardRoute(type: OnboardType)` and its view, built in the DOM with no shell, on `mainBody` with the header "start:" and the type's label.

## Steps

1. 🍻 `OnboardRoute` in `Screen.kt` beside `ConnectRoute`; `Screen.Onboard` reads the type from the `type` query param, as `ConnectRoute` does, a missing or unknown one leading to `ErrorRoute`.
2. 🍻 `viewOnboard.kt` (new): `viewOnboard` reads the route from context, content "Hello [label]"; `viewOnboardRoute` is a `routeBlock<OnboardRoute, NullContent>`.
3. 🍻 `viewPortal` branch. `AppContentFetcher` and `RouteDock` fall to their `else`.
4. 🍻 View doc row.
5. 🍻 `connectShell`: a "get started" `btn` to `OnboardRoute(type)` beneath each type's panel card, so it shows with the chosen panel.
6. 🍻 Compile: `:web:compileKotlinJs`, `:server:compileKotlin` clean.

## Decisions

- The type is the `type` query param, as on `ConnectRoute`.
- Not behind `starGate`; guests reach it.
