# Bounty: Stripe Connect Seller Services

## The Voyage

Let Streetlight users sell services they deliver (Website Developer, Performer, etc.) and get paid through Stripe Connect. Buyers pay through Stripe Checkout; money lands in the seller's own Stripe account; sellers may optionally give Streetlight a cut they choose.

An offering is what a seller sells. Offerings are services for now; the name leaves room for other kinds.

**Ground rules**
- No card or bank data touches Streetlight. Stripe hosts onboarding and checkout.
- We store Stripe IDs, seller status flags, and our own offering and payment data.
- Payments must be for **bona fide services**. Tips stay on the existing PayPal.Me link path.
- Webhooks are the source of truth for account status and payment outcomes.

## Key Decisions

| Decision | Choice | Why |
|---|---|---|
| Account config | Standard-equivalent, via **controller properties** (not `type`) | No platform fees; seller owns disputes/refunds; easy to add an Express path later |
| Charge type | **Direct charges** on the connected account | Pairs with Standard; seller is merchant of record |
| Streetlight's cut | Optional, seller-defined percent → `application_fee_amount` | Zero is allowed |
| Pricing model | "Stripe handles pricing" | No Connect fees for the platform |

Account types (Standard/Express/Custom) are legacy in Stripe's docs; controller properties are the current way. An existing account's configuration can't be changed later, so moving to Express means re-onboarding sellers onto new accounts (both can coexist).

## Fees (US, as researched Oct 2026)

| Who | Cost |
|---|---|
| Streetlight (platform) | $0 Connect fees with Stripe handling pricing |
| Seller | Standard processing: 2.9% + $0.30 per US card; +1.5% international; +1% currency conversion; $15 dispute |
| Seller, if cut set | Minus Streetlight's application fee |

Example: $50 service, seller sets 5% for Streetlight → Stripe $1.75, Streetlight $2.50, seller nets $45.75.

Stripe's fee is taken on the full charge. If "payer covers fees" stays the rule, gross up the price at checkout.

## Flows

### 1. Seller onboarding

1. Seller taps "Start selling".
2. Server creates a connected account (controller properties below), prefilling what we know (email, profile URL as business URL).
3. Server creates an **Account Link** (`type: account_onboarding`) and returns its URL.
4. Seller completes Stripe-hosted onboarding: login/email, business type (individual is fine), legal name, DOB, address, phone, SSN last 4 (US; full SSN if that fails), payout bank account, possible ID document.
5. Stripe redirects to our `return_url`. **This doesn't mean done.** Check account status.
6. `account.updated` webhook keeps `chargesEnabled` / `payoutsEnabled` / `detailsSubmitted` current.
7. Offerings go live only when `chargesEnabled` is true.

Account Link URLs are single-use. If expired or revisited, `refresh_url` hits our server, which mints a fresh link and redirects.

Existing Stripe users can use the same email during onboarding and may reuse their legal entity info, but they get a new connected account for Streetlight.

### 2. Defining offerings

1. Seller picks a role template (Website Developer, Performer, ...) which seeds fields.
2. Seller edits title, description, price, optional Streetlight cut (%).
3. Stored in our DB; no Stripe Product/Price needed (Checkout uses inline `price_data`).

### 3. Buying an offering

1. Buyer clicks "Book" / "Buy" on an offering.
2. Server inserts a `PENDING` payment row, computes the application fee, creates a Checkout Session **on the seller's account** (`Stripe-Account` header), returns `session.url`.
3. Buyer pays on Stripe.
4. Connect webhook `checkout.session.completed` (with `event.account` = seller) marks the payment `PAID`.

### 4. Refunds and disputes

With direct charges on Standard accounts, the seller handles refunds and disputes from their own Dashboard. We listen for `charge.refunded` and `charge.dispute.created` to keep `paymentStatus` honest. Refunding our application fee is optional (`refund_application_fee` when the refund is issued via API; `application_fee.refunded` event otherwise).

## Data

Table and column names stay provider-neutral. The `PaymentProvider` enum (`STRIPE` for now) steers provider-specific logic.

### SellerTable

A user's registration with a payment provider. Flags mirror the provider's webhooks and are never edited by hand.

| Column | Type | Notes |
|---|---|---|
| `id` | `SellerId` | |
| `starId` | FK | The selling user |
| `provider` | `PaymentProvider` | Unique `(starId, provider)` |
| `providerAccountId` | text | Unique per provider; Stripe `acct_...` |
| `configuration` | enum | `STANDARD` now; room for `EXPRESS` (values are provider-specific) |
| `country` | text | Fixed at account creation |
| `defaultCurrency` | text | From the account; guides offering pricing |
| `chargesEnabled` | bool | The "can accept payments" flag |
| `payoutsEnabled` | bool | Can be false while charges work |
| `detailsSubmitted` | bool | Separates "never finished onboarding" from "provider wants more" |
| `disabledReason` | nullable text | Stripe `requirements.disabled_reason`; lets us tell the seller why |
| `createdAt` / `updatedAt` | timestamps | |

### OfferingTable

| Column | Type | Notes |
|---|---|---|
| `id` | id | |
| `starId` | FK to `StarTable` | The owner; seller status is checked when the offering goes active |
| `role` | nullable `OfferingRole` enum | On hold: a role template fits services only, so the idea needs another form |
| `title` / `description` | text | |
| `priceCents` | int | |
| `currency` | text | Should match the seller's settlement currency |
| `platformCut` | int | Basis points, 500 is 5%; 0 to a cap we choose; default 0 |
| `isPublic` | bool | Hidden unless seller `chargesEnabled` |
| `createdAt` / `updatedAt` | timestamps | |

### PaymentTable

One row per purchase attempt. Stripe is the source of truth for money; this row holds the booking and what the seller must fulfill. Payment and fulfillment are separate statuses so "paid but not delivered" is expressible.

| Column | Type | Notes |
|---|---|---|
| `id` | id | Sent as `client_reference_id` + `metadata.paymentId` |
| `offeringId` | FK | |
| `sellerStarId` | FK | |
| `buyerStarId` | nullable FK | |
| `provider` | `PaymentProvider` | Snapshot |
| `providerAccountId` | text | Seller's account, snapshot at purchase |
| `amountCents` | int | Snapshot of price charged |
| `currency` | text | Snapshot |
| `platformFeeCents` | int | Snapshot of Streetlight's cut |
| `paymentStatus` | enum | `PENDING`, `PAID`, `EXPIRED`, `REFUNDED`, `DISPUTED` (webhook-driven) |
| `fulfillmentStatus` | enum | `OPEN`, `IN_PROGRESS`, `DELIVERED`, `CANCELED` (seller-driven) |
| `providerSessionId` | text | Stripe Checkout Session ID |
| `providerPaymentId` | nullable text | Stripe PaymentIntent ID |
| `createdAt` / `paidAt` / `updatedAt` | timestamps | |

Snapshot price, fee, and account on the row; the offering and seller can change later.

### ProviderEventTable (shared with supporter payments)

| Column | Type | Notes |
|---|---|---|
| `provider` | `PaymentProvider` | PK is `(provider, eventId)` |
| `eventId` | text | Stripe `evt_...` |
| `processedAt` | timestamp | |

Insert first; a duplicate means already handled, return 200.

## Our Endpoints

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/seller/onboard` | Create connected account if missing; return a fresh Account Link URL |
| `GET` | `/api/seller/onboard/refresh` | `refresh_url` target; mints a new link and redirects |
| `GET` | `/api/seller/status` | Our cached flags (charges/payouts enabled, details submitted) |
| `POST` | `/api/seller/dashboard` | Optional: Login Link / Dashboard pointer for the seller |
| `GET` | `/api/offering-roles` | Role templates |
| `POST` | `/api/offerings` | Create offering |
| `PATCH` | `/api/offerings/{id}` | Edit offering |
| `GET` | `/api/sellers/{starId}/offerings` | Public list of a seller's active offerings |
| `POST` | `/api/offerings/{id}/checkout` | Create payment row + Checkout Session; return `url` |
| `POST` | `/api/stripe/connect-webhook` | Connect events (from connected accounts) |

Connect events come through a **separate webhook endpoint** registered for "events on connected accounts", with its own signing secret. Read the raw body; verify the signature.

## Stripe API Map

### Create connected account

`POST /v1/accounts`

| Param | Value |
|---|---|
| `controller.fees.payer` | `account` |
| `controller.losses.payments` | `stripe` |
| `controller.requirement_collection` | `stripe` |
| `controller.stripe_dashboard.type` | `full` |
| `country` | Seller's country |
| `email` | Prefill |
| `business_profile.url` | Prefill: seller's Streetlight profile |
| `metadata.starId` | Our user ID |

Omitting controller properties entirely also yields Standard behavior, but being explicit documents intent. (Accounts v2 API is an alternative; v1 with controller properties is what the Java SDK covers broadly.)

### Create Account Link

`POST /v1/account_links`

| Param | Value |
|---|---|
| `account` | `acct_...` |
| `type` | `account_onboarding` |
| `return_url` | `https://.../seller/onboarded` |
| `refresh_url` | `https://.../api/seller/onboard/refresh` |

### Retrieve account

`GET /v1/accounts/{id}`: read `charges_enabled`, `payouts_enabled`, `details_submitted`, `requirements.currently_due`. Use on `return_url` landing as well as via webhook.

### Create Checkout Session (on the connected account)

`POST /v1/checkout/sessions` with header `Stripe-Account: acct_...`

| Param | Value |
|---|---|
| `mode` | `payment` |
| `line_items[0].price_data.currency` | offering currency |
| `line_items[0].price_data.unit_amount` | `priceCents` (grossed up if payer covers fees) |
| `line_items[0].price_data.product_data.name` | offering title |
| `line_items[0].quantity` | `1` |
| `payment_intent_data.application_fee_amount` | `round(price × cut%)`; omit when cut is 0 |
| `client_reference_id` | payment ID |
| `metadata.paymentId` | payment ID |
| `success_url` | `https://.../payments/{paymentId}?session_id={CHECKOUT_SESSION_ID}` |
| `cancel_url` | offering page |

Recurring services later: `mode: subscription`, `price_data.recurring`, and `subscription_data.application_fee_percent` (percent accepted directly there).

### Webhook events (Connect endpoint)

| Event | Action |
|---|---|
| `account.updated` | Refresh seller flags; activate/deactivate offerings |
| `account.application.deauthorized` | Seller disconnected Streetlight; mark inactive, hide offerings |
| `checkout.session.completed` | Payment → `PAID` (check `payment_status == paid`); store PaymentIntent ID |
| `checkout.session.async_payment_succeeded` / `_failed` | For delayed payment methods |
| `checkout.session.expired` | Payment → `EXPIRED` |
| `charge.refunded` | Payment → `REFUNDED` |
| `charge.dispute.created` | Payment → `DISPUTED` |
| `application_fee.created` / `.refunded` | Optional: track Streetlight's cut |

Every Connect event carries `event.account`; match it to `SellerTable` by `providerAccountId`.

## Testing

- Test-mode keys; Connect onboarding in test mode accepts test data (use Stripe's test SSN/bank values from the testing docs).
- Stripe CLI: `stripe listen --forward-connect-to localhost:8080/api/stripe/connect-webhook`
- Scenarios: onboarding completes → offerings activate; onboarding abandoned → link refresh; requirements come due later → offerings deactivate; purchase with 0% cut; purchase with cut; abandoned checkout → expired; seller refunds from Dashboard; dispute opened; seller deauthorizes; duplicate event delivery; bad signature rejected.

## Secrets / Config

- `STRIPE_SECRET_KEY` (platform key; used with `Stripe-Account` header for seller operations)
- `STRIPE_CONNECT_WEBHOOK_SECRET` (separate from the platform webhook secret)

## Reefs Charted

- **Country coverage:** Connect isn't available everywhere; sellers in unsupported countries fall back to PayPal.Me links.
- **Cut cap:** decide a maximum `platformCut` so a mis-entry can't eat a seller's payment.
- **Currency:** offering currency should match what the seller's account can settle, or conversion fees apply.

## Later Voyages

- Express configuration path (Streetlight handles pricing; $2/active account/month + 0.25% + 25¢ per payout; we carry more liability).
- Recurring services (subscriptions with `application_fee_percent`).
- Embedded onboarding/components instead of redirect.

## Resources

- Connect overview: https://docs.stripe.com/connect
- Connect pricing: https://stripe.com/connect/pricing
- Standard connected accounts: https://docs.stripe.com/connect/standard-accounts
- Controller properties: https://docs.stripe.com/connect/migrate-to-controller-properties
- Account types (legacy): https://docs.stripe.com/connect/accounts
- Configuration migration (Standard → Express later): https://docs.stripe.com/connect/configuration-migration-guide
- Accounts API (create): https://docs.stripe.com/api/accounts/create
- Account Links API: https://docs.stripe.com/api/account_links
- Direct charges: https://docs.stripe.com/connect/direct-charges
- Collect application fees: https://docs.stripe.com/connect/marketplace/tasks/app-fees
- Making API calls for connected accounts (`Stripe-Account` header): https://docs.stripe.com/connect/authentication
- Connect webhooks: https://docs.stripe.com/connect/webhooks
- Checkout Session API: https://docs.stripe.com/api/checkout/sessions/create
- Testing Connect: https://docs.stripe.com/connect/testing
- Stripe CLI: https://docs.stripe.com/stripe-cli
- Java SDK: https://github.com/stripe/stripe-java
- Monetizing payments with Connect: https://support.stripe.com/questions/monetizing-payments-with-stripe-connect
- Tips & donations requirements: https://support.stripe.com/questions/requirements-for-accepting-tips-or-donations

## Progress: Seller Onboarding (long bounty, 2026-10-13)

### Done
- `model`: `Seller`, `PaymentProvider`, `SellerConfiguration`, `CapabilityStatus`, `SellerOnboarding` in `Seller.kt`; `Api.Sellers` with `Onboard`, `Onboard.Refresh` (plain node, redirect target) and `ReadStatus`.
- `server`: `SellerTable` (PK `(star_id, provider)`, unique `(provider, provider_account_id)`), `SellerTableDao` as `dao.seller`; `PaymentClient` / `ProviderAccount` / `ProviderEvent` in `server.model`; `StripePaymentClient` (Ktor, JSON, Accounts v2) and `StripeWebhook.kt` (signature check, thin event parse); `datascope/Seller.kt` (`onboardSeller`, `refreshSellerLink`, `readSellerStatus`, `applyProviderEvent`); `serveSellers`; Connect webhook in `configureWebhooks.kt`.
- `web`: `SellerClient`, `SellerEditor` (onboarding guarded by `DropWhileBusy`), "selling" tab in `starConfigTabs` with `sellerSection`.
- Environment: `EnvKey` holds every key the server and daemon read; `HOST_ADDRESS` is read as `hostAddress` on `DataScope`, and every outbound link (seller links, email links) starts with it.
- Tests: `SellerApiTest` (7), `StripeAccountTest` (4), `SellerSectionTest` (4). All pass.
- Tried in the sandbox: account creation, onboarding link, Stripe-hosted onboarding, return to the tab, under-review stage.

### Decisions
- Separate `SellerEditor` rather than growing `AccountEditor`, which holds credentials only.
- Ktor HTTP client over the Stripe Java SDK, matching `PostmarkEmailClient`; no new dependency.
- Accounts v2 (`/v2/core/accounts`, `/v2/core/account_links`), pinned to `Stripe-Version: 2026-09-30.endive`. Stripe refuses v1 account creation for new platforms. Standard maps to `dashboard: full`, both collectors `stripe`, merchant `card_payments` requested. The v2 account link takes no `configurations` field.
- Seller state follows v2 rather than v1 flags: `chargeStatus` and `payoutStatus` as `CapabilityStatus` (`Active`, `Pending`, `Restricted`, `Unsupported`) from merchant `card_payments` and `stripe_balance.payouts`; `isAwaitingSeller` when a requirement due now awaits the user; `statusReason` from the first `card_payments` status detail code, kept only while restricted. These replace the map's `chargesEnabled`, `payoutsEnabled`, `detailsSubmitted` and `disabledReason`.
- Stripe marks a capability `restricted` while it verifies details. A restriction whose due requirements all await Stripe reads as `Pending`.
- The tab's stages: not started, awaiting seller ("Continue setup"), under review ("Check back later", no action), restricted (reason and "Update details"), ready (Dashboard link, note if payouts are not active). The tab reads status when opened; it does not update live.
- Webhook takes thin events: `v2.core.account.updated`, `[requirements].updated`, `[configuration.merchant].updated` and `.capability_status_updated` re-read the account; `v2.core.account.closed` and `v1.account.application.deauthorized` delete the seller row.
- "Link an existing Stripe account" is the same flow: Standard onboarding lets an existing Stripe user sign in with their email and reuse their details, on a new connected account. OAuth linking is legacy and not used.
- Account events re-read the account from Stripe, since event order is not guaranteed. Unknown accounts are ignored.
- A closed or deauthorized account deletes the seller row, so the star can onboard again onto a fresh account.
- `ReadStatus` re-reads from Stripe while charges or payouts are not active; this covers the `return_url` landing.
- `return_url` is `StarConfigRoute`; the refresh route mints a new link and redirects, or falls back to `StarConfigRoute`.
- No Login Link endpoint: Standard sellers use the full Stripe Dashboard, linked directly.
- No AuthTokens of our own: Stripe's links are single-use, the refresh route is behind `authGate`, the webhook is signed.
- `ProviderEventTable` deferred to the payments bounty; account events are idempotent once re-read.
- Webhook path is `/webhooks/stripe/connect`, beside `/webhooks/postmark/{secret}`.
- `STRIPE_SECRET_KEY` is read on first call, so a dev server without it still starts.
- Country is fixed at `US`; US-only is the shape for now.
- Double onboarding is guarded on the client only; an `Idempotency-Key` on account creation would close it on the server if needed later.

### Open
- No webhook event has reached the server yet. Local forwarding: `stripe listen --events '<types above>' --events-from @accounts --forward-to localhost:8080/webhooks/stripe/connect`, its `whsec_` in `STRIPE_CONNECT_WEBHOOK_SECRET`.
- `business_profile.url` is unset: Stripe is likely to refuse a localhost profile URL in dev.
- Production needs a Flyway migration for `seller`; the navigator writes it once the shape is stable.

## UI Trials Before Live Keys

Each in the sandbox with test keys and the listener running. A trial passes when the tab shows the stage named and the `seller` row agrees (checked with psql).

### Onboarding
- A star with no seller account sees "Start selling"; clicking creates one account at Stripe and one `seller` row, and lands on Stripe's onboarding.
- A double click on "Start selling" creates one account, not two.
- Leaving onboarding early and returning shows awaiting seller; "Continue setup" resumes on the same account.
- An expired or revisited onboarding link reaches the refresh route and lands on a fresh link.
- Finishing onboarding returns to the tab showing under review, then ready once Stripe verifies.
- A star who already uses Stripe signs in with that email during onboarding and reuses their details.

### Status Changes
- A webhook event reaches the server with `[200]` and updates the row without opening the tab.
- A requirement that comes due later (Stripe test helpers, or the Dashboard) moves a ready seller to awaiting seller.
- A restricted account shows its reason and "Update details" leads to a Stripe page that asks for it.
- Payouts not active while charges are shows ready with the payouts note.
- Closing the account, or removing Streetlight's access from the seller's Stripe Dashboard, deletes the row, and the tab offers "Start selling" again.
- An event with a bad signature is refused with `400` and changes nothing.

### Surroundings
- A guest account does not see the selling tab.
- The Stripe Dashboard button opens the seller's dashboard.
- Return and refresh links start with the production `HOST_ADDRESS`, not localhost.

### Before Switching Keys
- Connect platform profile, branding and live activation complete in the Dashboard.
- A live Connect webhook destination, thin payload, events from connected accounts, at `{HOST_ADDRESS}/webhooks/stripe/connect`, with the event types above; its secret in production `.env`.
- `seller` migration applied in production.
- `business_profile.url` decided: prefill the star's profile URL, or leave it to onboarding.

## Progress: Invoices (2026-10-16)

A seller sends a Stripe invoice for an offering; `PaymentTable` holds one row per invoice, and `Payment` is its DTO. `PaymentTable` replaces the Checkout-shaped plan above: `providerInvoiceId` and `invoiceUrl` in place of the session id, `Draft`/`Open`/`Void` statuses, and a `buyerEmail` beside the nullable `buyerStarId`.

`CustomerTable` holds one row per buyer on a seller's provider account, unique on account and email, with the `cus_` id Stripe returns. A new payment names a `customerId`, or an email whose customer is read or created. `createPayment` writes a Draft row, then creates the invoice on the connected account (direct charge, `application_fee_amount`, `send_invoice`, due in 30 days), adds one line, sends it, and stores its id, hosted URL and status. Thin events `v1.invoice.paid`, `v1.invoice.voided` and `v1.invoice.marked_uncollectible` re-read the invoice and update the payment. Each Stripe call carries an `Idempotency-Key` from the payment or customer id.

### Open
- Deleting an offering or seller is blocked once a payment references it. Confirm that suits a money record.
- Whether a payment carries a quantity.
- Whether a payment carries a seller's note shown on the invoice.
- `ProviderEventTable` stays a possibility, for webhook work that is not idempotent.
- The Connect event destination needs the three invoice event types added in the Dashboard.
- Stripe sends no invoice emails from a sandbox; check the invoice in the connected account's Dashboard instead.
- A failed Stripe call leaves the payment as a Draft row with no invoice.
- Days until due is a constant of 30; whether the seller sets it.
- Refunds and disputes arrive on charge events, not handled yet.
