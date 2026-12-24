# Star Dash Tabs

Give `viewStarDash` addressable tabs from a `StarDashTab` enum, carried on `StarDashRoute`, on the shape of `StarConfigRoute` and `StarConfigTab`.

## Shape

- `StarDashRoute` becomes `data class StarDashRoute(val tab: StarDashTab? = null)` with `tabParam`, `of(parameters)`, `screenKey = "star-dash"` and `toRelativePath` writing the param.
- `StarDashTab`: `Overview(SvgFile.Dashboard)`, `Sandbox(SvgFile.Flask)` — today's two tabs.
- `viewStarDash` builds the tabs inline, on `lazyTabs` as the dash used before.

## Steps

1. 🍻 Enum and route in `StarRoute.kt`; `Screen.StarDash` parses with `StarDashRoute.of(this)`.
2. 🍻 Call sites: `wireStarHelm` uses `StarDashRoute()`; `RouteDock` and `AppContentFetcher` match `is StarDashRoute` unchanged.
3. 🍻 `viewStarDash` takes `route: StarDashRoute` from the context, merges dock state on it, and renders `starDashTabs()`; `sandboxContent` loses `private` to be reached from the new file.
4. 🍻 View doc: tab-route convention under Screens and Routes; `starDashTabs` row.
5. 🍻 Compile: `:web:compileKotlinJs` clean.

## Decisions

- `lazyTabs` kept over `tabs`, since the dash built its panels lazily already.
- Icons: Dashboard for overview, Flask for sandbox.

## Open Questions

- Settled: e-commerce moves to the dash; title becomes "Dashboard".
- `docs/bounty/star-config.md` still plans Stripe and Offerings as config routes.

## Move E-Commerce

1. 🍻 `StarDashTab.ECommerce` (label "e-commerce", BuildingStore) between Overview and Sandbox; removed from `StarConfigTab`.
2. 🍻 `starDashTabs` renders `sellerConfigPanel()`; its branch leaves `starConfigTabs`. No dependency on `AccountEditor`, so nothing else moved.
3. 🍻 Server: Stripe onboarding return URL (`refreshSellerLink`) and the refresh fallback (`serveSellers`) point to `StarDashRoute(StarDashTab.ECommerce)`.
4. 🍻 `StarDashRoute.title` is "Dashboard".
5. 🍻 Compile: `:web:compileKotlinJs`, `:server:compileKotlin` clean.
