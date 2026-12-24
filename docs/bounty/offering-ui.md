# Offering UI

A star lists the offerings they sell in the e-commerce tab, creates one, and edits one. The tab shows `sellerConfigPanel`, with the offering list below the Stripe status, until an `OfferingEdit` is staged in `SellerConfig`; then `offeringEditForm` takes its place. The shape probes how the whole star config will later consume route parameters.

## Steps

1. 🍻 `OfferingTableDao`, the row transforms in `OfferingTable.kt`, `OfferingTable` in `initDb`, `dao.offering`.
2. 🍻 `Api.Offerings`: `ReadMine`, `Create`, `Update`.
3. 🍻 `OfferingService.kt`: create, update and read, with the image stored through `checkImageAndStore` and the owner checked on update. `serveOfferings` registered in `serveApi`.
4. 🍻 Web: `OfferingClient`, `api.offering`, `TestOfferingClient`.
5. 🍻 `SellerConfig` holds the offerings and the staged `OfferingEdit`; `OfferingEditor` is built from the edit and saves it through `submitSuspend`.
6. 🍻 Views: `offeringsForm` beside `stripeConnectForm`, `offeringEditForm`, and `sellerConfigPanel` switching between them.
7. 🍻 Price and cut as text: `toCentsOrNull` and `toCentsLabel` in `streetlight.model.data`, with a unit test.
8. 🍻 Tests: an API test for create, update and the owner check; a view test for creating, editing, and the guard on a missing price.
9. 🍻 Compile, run the suites, amend the documents.

## Decisions

- The navigator's begun shape was kept: `SellerConfig` stages the edit, `SellerConnector` and `stripeConnectForm` hold Stripe. `OfferingEditor` is built per edit, as `CityEditor` is, and takes no scope since the form launches its save.
- An offering is created in the currency of the star's seller account, or `usd` without one.
- `updateOffering` writes only where the offering and the caller's star match, so another star's offering reads as not found.
- The platform cut is typed as a percent and stored in basis points; text that is not a number becomes `-1`, which the validity flags.
- `SellerConfigTest` became `StripeConnectFormTest`, mounting `stripeConnectForm`, since `sellerConfigPanel` now builds its own models.
- `typeIn(label, text)` joins `ViewUtility` for plain text fields.
- A gremlin met on the way: in `OfferingEditor`, `edit` inside a state setter resolved to the constructor parameter, so typing a price restored the starting edit. The setters read `this.edit`.
- Suites: model 19, server 120, web 24, all passed.

## Open Questions

- `isActive` is never set; an offering stays inactive. Activation, tied to the seller's charge status, is the next step of `stripe-connect.md`.
- `SellerConnectorState.offeringEdit` is unused since `SellerConfig` stages the edit. Remove it?
