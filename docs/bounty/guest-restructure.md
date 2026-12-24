# Guest Restructure

Decided 2026-12-17: only a signed-in account shares content, and a guest account is the light way to have one. An account owns what it shares, so it can change it and delete it, while giving a bare minimum of sensitive information. Browsing needs no account.

This is a scan of what does not yet follow that. Paths under `server` are from `server/src/main/kotlin/streetlight/server`.

## Signed-out writes

Every other endpoint that stores content is behind `authGate { }`. Comments moved there with gremsweep-serveTalk.

- **`plugins/serveFeedback.kt:15`**: `Feedback.Create` accepts signed-out callers; since the rate limit sweep it has the `Submissions` limit and a length cap. `FeedbackTest` (e2e) expects it, and `docs/testing.md:10` uses it as its example.
- **`plugins/serveBug.kt:19`**: the same for `Bugs.Report`. `BugApiTest` and `BugTest` expect it.
- **`routes/serveRequests.kt:10`**: settled 2026-12-17. `RequestBox` stays open: an audience at a show or on the street asks for songs without an account. Under `Submissions`.
- **`db/dao/PostTableDao.kt:84`**: `create` takes a null caller and sets such a post `Live`, past the review. Its one route passes a caller. `toPostRecord` (253) takes null as well.
- **Nullable callers** (`EventTableDao.createEvent`, `EventService`, `LocationService`, `ImageService`): settled 2026-12-17. Every route passes its caller; `null` comes only from the crawler (events and locations it finds) and a galaxy image named by url, both by design.

- Moved 2026-12-17: a lapsed guest's content goes to `auto-delete-guest.md`, which keeps the site's promise to delete it.
- Settled 2026-12-17: feedback and bug reports stay open to signed-out visitors, as messages to us, under `Submissions`.
- Settled 2026-12-17: `PostPermission` reads Guests, Registered Accounts or Galaxy Hosts, and `CreatePost` follows it.

## Content its owner cannot delete

- **Comments**: settled 2026-12-17. `Talk.DeleteComment` lets the author delete; one with replies stays as "[deleted]", one without goes. Moderators: `moderator-comment-delete.md`.
- **Events**: moved to `delete-event.md`.
- **Locations, galaxies, media, offerings**: no delete endpoint.
- **The account**: no way to delete it. Deleting a star row would cascade to comments, media and offerings, and leave posts, events, locations, galaxies, feedback and sent messages without an owner.
- **`web/interop/wirePostMenu.kt`**: settled 2026-12-17; "remove" shows only on your own posts.

## Lapsed guests

- A guest signs back in only within 30 days of its last activity (`GUEST_ACTIVITY_PERIOD`, klutch `Authorizer.kt:274`). After that its content stays up with nobody able to delete it, and nothing cleans it up. The cookie lasts 400 days.
- The app keeps no way back in for a guest who signs out: `compose-guest-sign-in.md`.

## Wording

- **`web/shell/privacyPolicyShell.kt:81, 102`**: says signed-out users can share posts after a moderator's review, and cannot remove them. Neither holds now. Line 102 also promises a removal request feature.
- **`privacyPolicyShell.kt`, "Creating a Streetlight account"**: lists a password as required, which a guest does not have, and says email addresses are not gathered yet.
- **`web/layout/cellGrid.kt:207`**: `starCell` labels a missing user "Guest", which now means an account with a name.
- Settled: "[Former Guest]" became "[deleted]".

## Leftover code

- Settled 2026-12-17: `GuestTable`, `GuestTableDao`, `Guest`, `GuestId` and `eventSignUp.kt` scuttled.

## Questions

1. Settled in `data-deletion.md`: when an account is deleted, does what it shared go too? Recommendation: comments, posts and media go; events, locations and galaxies others rely on stay without an owner.
