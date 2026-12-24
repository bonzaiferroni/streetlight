# Privacy Policy

The policy describes the site of some months ago. Each statement was checked against the code on 2026-12-20. The wording below is a draft for the navigator to make their own.

The text is in `web/src/commonMain/kotlin/streetlight/web/shell/privacyPolicyShell.kt`.

## No Longer True

| The policy says | The code does |
|---|---|
| Signed-out users can share posts, reviewed by a moderator before they show | Posting needs an account, a guest's or a registered one. Nothing waits for review (`post-review.md`) |
| A signed-out user's post cannot be removed, and a removal request is coming | There are no such posts |
| A password is required | A guest has none |
| "At this early stage of development we do not gather email addresses" | Sign-up takes an optional email, and it is used for verification and password resets |
| "Easily remove it" | Posts and comments can be removed. Events, locations, galaxies, media, offerings and accounts cannot (`data-deletion.md`, `delete-event.md`) |
| Guest accounts are deleted after 30 days without activity (said in the app, not the policy) | Nothing deletes them (`auto-delete-guest.md`) |

The section "Upcoming sections" ends in a leftover test: "this is a code test! val = 20".

## Not Said

- **Cookies and browser storage**: a cookie for the session, one for a guest's account, and preferences in `localStorage`, the last username typed among them. None of them track.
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
>
> #### What you share
>
> What you post is public, along with your username and when you posted it. You can remove your own posts and comments at any time.
>
> Please think twice before sharing a home as a location. A place on the map is among the most sensitive things you can share here.
>
> When you give us a link for an event or a place, we look there for an image meant for sharing, and show it with your post.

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

"Deleting your account" is in the policy since 2026-12-21, written with account deletion. It settles questions 2 and 3: deletion is built, for everyone.

## Questions

1. How long are the server's logs kept? The policy should name a period, and nginx's rotation should match it. Recommendation: 14 days, the usual default, once checked on the server.
2. Deletion of an account is promised to no one today. Launch with "write to us and we will delete it", or build it first? Recommendation: launch with the sentence, and keep it by hand until `data-deletion.md` is done.
3. Until guests are deleted as promised, should the app's wording change? Recommendation: build the deletion. It is a small daily job, and the promise is the reason to choose a guest account.
4. Fonts and scripts could be served from our own server, which would strike most of the list of services. Recommendation: after launch, but it suits us.

None of this is legal advice. If a lawyer ever looks the policy over, these two tables are the place to start.
