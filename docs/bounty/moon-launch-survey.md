# Launch Survey

Every open bounty of the main site, sorted by whether the launch needs it. Read on 2026-12-20, with the claims that matter checked against the code and the live server. Music and the compose app are left out, as they can follow.

The measure used: would a stranger arriving on the first day be let down, misled, or put at risk? Everything else can wait.

## Needed: the promises we make

| Work | Why | Bounty |
|---|---|---|
| Privacy policy | It describes an older site, and says we gather no email addresses, which we do | `moon-privacy-policy.md` |
| Delete lapsed guests | The sign-up form says it happens after 30 days. Nothing does it | `auto-delete-guest.md` |
| A way to ask for deletion | The policy says information is easy to remove. Writing to us is enough for now | `data-deletion.md`, later |
| Business subdomain | Offered in the pitch, not served. Serve it, or say "coming soon" | `moon-live-hosts.md` |

## Needed: what a stranger meets first

| Work | Why | Bounty |
|---|---|---|
| Connect pitches | Tech and Host read "content coming soon", and Bard speaks only of music | `onboard-content.md` |
| Onboarding for three roles | Bard, Tech and Host arrive at the words "hello Onboarder!" | `onboard-content.md` |
| Placeholder docs | Two site docs are placeholders: About shows "[Intro Content]" and the Roadmap "[information]". The Help tab of Help & Feedback says only "yer help" | the Support documents voyage for Help, none for the others |
| Link previews | A shared event shows a bare address | `moon-link-previews.md` |
| Event comments | The tab on every event says "coming soon". Hide it, or build it | none |

## Needed: keeping order

| Work | Why | Bounty |
|---|---|---|
| Venue claims | Who may claim a venue, and how a claim is noticed. Settled 2026-12-23 | `moon-location-claims.md` |
| A report that arrives | The "report" button on a post does nothing when pressed. `FlagTable` exists and nothing writes to it. The least that works is a message to an admin | `moon-reports.md` |
| A way to stop messages | Anyone, guests included, can message anyone, and nobody can be blocked | `moon-reports.md` |
| An admin can remove anything | Today: posts, and events through the API with no button. Not comments, locations, media or galaxies | `moderator-comment-delete.md`, `delete-event.md` |
| The policies on a page | Eleven are stored, and no page shows them | `agent-facing-docs.md`, step 1 |

## Needed: the ship herself

| Work | Why | Bounty |
|---|---|---|
| Fresh migrations | Decided. The server and dev agree only through `raiseSchema` today | yours |
| ffmpeg and nginx on the server | Two steps already written down | `deploy-points.md` |
| The crawler's connection | No road to the live database yet, and a dropped connection ends the crawler | `moon-crawler-connection.md` |
| The daily checkup | Ready to use as it is | `log-monitor.md` |

## Small Gremlins Worth an Hour

- `EventEditor.kt`: what is typed under "Original Source" is dropped on save. Still true (`web-gremlins.md`).
- `EventScout.kt`: the event search never lists anything, so an event already on the site cannot be chosen. Still true (`web-gremlins.md`).
- `moon-crawler-review.md`: quiet until there are reviewers.
- `serveEvents.kt`: `/qr` redirects to `/event-portal/<id>`, whose route is commented out, so it leads nowhere.

## Can Wait

| Work | Bounty |
|---|---|
| Data export | `data-export.md`. The policy no longer promises it |
| Hosts and claims | `delegate-galaxy-host.md`, `event-claiming.md`, `dashboard.md` |
| Agents | `agent-interface.md`, `agent-facing-docs.md` |
| Password obfuscation | `scuttle-pw-obfuscation.md`. Waits well, but is cheapest before launch |
| Screens | `star-config.md`, `star-ui.md`, `touch-targets.md`, `view-transition-review.md`, `reintroduce-show-all.md`, `travel-marker.md`, `subdomain-view-slug-availability.md` |
| Under the deck | `dao-query-layers.md`, `upgrade-image-encoder.md`, `earth-clustering-efficiency.md`, `build-issues.md` |

## Looks Finished

Every step in these is marked done or the text says so. I did not check them against the code line by line. If ye agree, they can move to `complete`:

- Web and server: `onboard-route.md`, `galaxy-city-feeds.md`, `onboarder-city-field.md`, `parse-onboarder.md`, `side-tabs.md`, `star-dash-tabs.md`, `svg-flair.md`, `offering-ui.md`, and `connect-route.md`, whose last step moved to `onboard-content.md`.
- Compose: `home-content.md`, `tabs.md`, `buttons.md`, `scheme-bg.md`, `feed-filters.md`, `galaxy-event-views.md`, `entity-detail.md`.

## A Suggested Order

1. Fresh migrations, then a deploy to the live server with no announcement. Everything after is tried where it will live.
2. The crawler's connection, so the map fills while the rest is finished.
3. The promises: policy, guests, subdomain.
4. The first impression: pitches, placeholders, link previews.
5. Keeping order: claims, reports and removal. After this, strangers can come.
