# Privacy Policy

The policy describes the site of some months ago. Each statement was checked against the code on 2026-12-20, and again on 2026-12-24. The wording below is a draft for the navigator to make their own.

The text is in `server/src/main/kotlin/streetlight/server/docs/PrivacyDoc.kt`.

## Outline

Settled with the navigator on 2026-12-25. Each section is rolled in the porthole and carried to the source once settled. The introduction is kept, and comes last for its line on removing information.

1. Information you share: **done**
2. Your account, with "Deleting your account" as its last part: **done**
3. Information collected automatically: **done**
4. Information shared with third parties: **done**
5. Data retention: on the page, but short for a section of its own. It may grow, or join another, once each section has had its first pass
6. Security: **done**
7. Changes and contact: **done**. The Disclosures page is named without a link until `disclosure-page.md` is done
8. Introduction: **done**

The first pass was finished on 2026-12-27. Next is a look at the whole, and whether any content should move between sections.

"People, agents and daemons" is left to two documents of their own, `streetlight-roles-doc.md` and `streetlight-crawler-doc.md`. What AI services receive when an agent helps us run the site is covered under third parties. That part is true once `admin-agent-access.md` and `disclosure-page.md` are done.

"Information shared on Streetlight" and "Upcoming sections" are gone from the page.

The age requirement went to `terms-of-use.md` on 2026-12-27. One line on it is under "Your account".

"Your choices" was drafted and left out on 2026-12-26: what a user can do on the site today says little about privacy that "Your account" does not. It could return with `data-export.md`.

## No Longer True

| The policy says | The code does |
|---|---|
| Signed-out users can share posts, reviewed by a moderator before they show | Posting needs an account, a guest's or a registered one. Nothing waits for review (`post-review.md`) |
| A signed-out user's post cannot be removed, and a removal request is coming | There are no such posts |
| A password is required | A guest has none |
| "At this early stage of development we do not gather email addresses" | Sign-up takes an optional email, and it is used for verification and password resets |
| "Easily remove it" | Posts, comments, events and accounts can be removed. No endpoint deletes a location, galaxy, media, offering or skill |

## Not Said

- **Cookies and browser storage**: a cookie for the session, one for a guest's account, and preferences in `localStorage`, the last username typed and the last place viewed on the map among them. None of them track.
- **Addresses**: the web server's log records IP addresses, and rate limits count by them.
- **Reports**: feedback and bug reports carry the browser's user agent, the platform, and the screen or path they were sent from.
- **Spirit Vision**: while it is on, the center of the map you are looking at is sent to others looking within 50 km. It is never stored, and it is where the map is, not where you are. The server still serves it, but I found nothing in the web app that turns it on today, so this can be left out until something does. The same goes for the Spirit Vision check in `deploy-points.md`.
- **Outside services** a visitor's browser reaches: Google Fonts, jsDelivr, Cloudflare's cdnjs, OpenFreeMap for the map, and Amazon for its elevation. Each sees the visitor's address.
- **Outside services** that handle data for us: Postmark (email), Stripe (sellers and payments), OpenStreetMap's Nominatim (the places searched for), and OVH (the server, images and audio).
- **Information we gather ourselves**: the crawler reads events published on other sites, and posts them with their source.
- **Agents and daemons**: some accounts are not people, and their names say so.

## Draft

To replace "Using Streetlight without an account" and "Creating a Streetlight account":

> #### Browsing
>
> You can browse nearly all of Streetlight without an account. We keep no profile of you when you do.
>
> #### A guest account
>
> To share something or to join a conversation, you need an account. The lightest is a guest account, which asks only for a username. A cookie on your device is what proves the account is yours, so clearing your cookies ends your access to it.
>
> #### A registered account
>
> A registered account has a password, so you can sign in from any device. We never store the password itself, only a hash that can check it.
>
> An email address is optional. We use it to reset your password and to tell you when your account changes. We send nothing else unless you ask us to.

To be added:

> ### What the site records on its own
>
> * **Cookies**: one keeps you signed in. We use none for tracking or advertising.
> * **Your browser's storage** holds your preferences, such as your theme.
> * **Server logs** hold the address each request came from. We use them to keep the site healthy and to stop floods, and delete them after [period].
> * **Feedback and bug reports** include your browser's name and the page you were on, so we can find the problem.
> * **Spirit Vision** (once it can be turned on), shows others nearby where your map is centered. It is off unless you turn it on, and we do not store it.
>
> ### Services we rely on
>
> Your browser loads fonts, scripts and map tiles from Google, jsDelivr, Cloudflare, OpenFreeMap and Amazon. Each can see your network address, as any website can.
>
> We send data to others only to do what you asked: Postmark delivers our email, Stripe handles payments, OpenStreetMap finds the places you search for, and OVH hosts the site and its files.
>
> ### Who is who
>
> Some accounts on Streetlight are not people, and their names always say so. A name ending in `_daemon` is a program of ours. A name ending in `_agent` is an AI agent, and a person answers for what it does.
>
> Our crawler daemon gathers events that others have published on the web, and links each one back to its source. If one is yours and you would like it changed or removed, [tell us](Help & Feedback).

## Done

"Deleting your account" is in the policy since 2026-12-21, written with account deletion. Guests are swept after 30 idle days by `TableDaemon`, so that promise is kept as well. The 30 days for backups are on the page too, and wait for `backup-retention.md`.

## What a Deletion Leaves

The section was checked against every table that points at an account, on 2026-12-24. Its lists hold: a kept row loses the account's id, and a trigger clears the copied username with it. Four things stay that it does not mention:

| Kept | Why |
|---|---|
| Feedback and bug reports, without a name. What was typed in them stays | `star_id` is set to null |
| An edit made to a location, without a name | The same, in `edit_log` |
| An email address that our mail bounced from | `bounced_email` holds it by address, so we do not write to it again |
| A buyer's email address, in the seller's record of the payment | `payment.buyer_email`. The section says "we delete your email address" |

A draft to add to "What we keep":

> * **Feedback, bug reports and edits to locations** are kept. Your name is removed.
> * **Payments you made** stay in the seller's records, with the email address you paid with.
> * If our mail to your **email address** was returned, we keep the address so we do not write to it again.

## Questions

1. The server's logs are deleted after 14 days, settled 2026-12-25. Setting it on the server is a step in `deploy-points.md`.
2. Fonts and scripts could be served from our own server, which would strike most of the list of services. Recommendation: after launch, but it suits us.
3. Other policies say what happens to information if the organization is sold or merged. Streetlight does not stand to be, so ours says nothing for now. The navigator is keeping the idea in mind, and how it may relate to us.

None of this is legal advice. If a lawyer ever looks the policy over, these two tables are the place to start.
