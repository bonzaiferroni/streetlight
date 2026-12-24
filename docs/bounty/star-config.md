# Star Config

Rebuild the star config screen on the subrouter, so each part of it is a route: the tabs of today, the Stripe connection, the offerings, and the pages still to come. `LocationConfigRoute` follows on the same shape.

## Background

- The subrouter is drafted on the sandbox (`docs/bounty/subrouter.md`): `SubRoute<R>` in `koala.model`, `subrouter` in `koala.dom.layout` with `SubrouterCss`, and `SandboxRoute` as the sealed family it is tried on. The view doc's Subroutes section states the shape.
- The navigator is working with the sandbox UI before this starts; its look and behavior may change first.
- The e-commerce tab, with the Stripe connection and the offerings, has moved to the star dash as `StarDashTab.ECommerce` (`docs/bounty/star-dash-tabs.md`). The Stripe, Offerings and `OfferingRoute` rows below are no longer this screen's.
- That tab already probes the staged shape (`docs/bounty/offering-ui.md`): `SellerConfig` stages an `OfferingEdit`, and `sellerConfigPanel` swaps to `offeringEditForm` while one is staged. The view doc's Staged Edits section states it.

## Routes

`StarConfigRoute` becomes a sealed interface implementing `SubRoute<StarConfigRoute>`, every route sharing `Screen.StarConfig` as its `screenKey`, parsed with a `PathParse` as `parseSandboxRoute` and `parseEarthRoute` are.

| Route | Content | Breadcrumbs |
|---|---|---|
| Index | A detailed index of the routes within the screen | Config › [Username] |
| Account | Email and password, today's account tab | Config › Account |
| Connect apps | PayPal, Venmo and Cash App, today's connect apps tab | Config › Connect Apps |
| Stripe | The Stripe connection, `stripeConnectForm` | Config › Stripe |
| Offerings | The offering list, `offeringsForm` | Config › Offerings |
| `OfferingRoute(offeringId: OfferingId?)` | One offering's editor; `null` for a new one | Config › Offerings › [Offering Title] |
| Register | Registration of a guest account, today's `registerAccountForm` | Config › Register |
| Delete account | Deletes the account and its data | Config › Delete Account |

The navigator knows of a handful more routes to come.

Breadcrumbs open with "Config", which leads to the index. Each crumb above the current route links to its route, as "Offerings" leads to the offering list.

## Steps

To be staged when the bounty starts. The likely course:

1. Declare the `StarConfigRoute` family and its parse, replacing the object.
2. Rebuild `viewStarConfig` on `subrouter`, one branch per route, retiring `starConfigTabs`.
3. Drive the offering edit from `OfferingRoute`: the Edit button navigates, and the route decides the `OfferingEdit` that `OfferingEditor` starts from, in place of `SellerConfig` staging it from a click. Saving or leaving returns to the offerings route.
4. The register route for guests, in place of the branch in `viewStarConfig`.
5. The delete account route, with its endpoint.
6. Documents, and a `## Tests Wanted` list for what settles.

## Decisions

- A sealed interface over a route with a `subRoute` and a nullable id: each route carries only what it means, and the view's `when` must handle each.
- A new offering is `OfferingRoute(null)`, not a route of its own.
- The layout is `subrouter`, generic over the route family, so `LocationConfigRoute` and later config screens take it up.

## Open Questions

- The index crumb reads the username, and an offering's crumb its title, which loads after the route changes. `crumbLabel` is read once per route change; a label that arrives later needs it to be a `Tap`, or the crumb to rebuild when the data lands.
- `StarConfigRoute` is named in the star helm (`wireStarHelm`). The Stripe return and refresh URLs now reach `StarDashRoute`.
- The paths of the routes, such as `/star-config/offerings/{id}` and `/star-config/offerings/new`.
- Whether the index lists every route with a line on each, or a chosen few.
- Where `SellerConfig` and `SellerConnector` are built once the tabs are routes: per route, or once for the screen so the offering list survives a trip to an offering and back.
- Offering activation (`isActive`) is a later bounty, tied to the seller's charge status (`stripe-connect.md`).

## Testing

Per `docs/testing.md`: no tests while the shape is a prototype. Once it is stable, the tests wanted are listed in the package documents and written then.
