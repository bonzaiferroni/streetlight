# Auto-Delete Guest

Keep the promise the site already makes: "Guest accounts and user data are automatically deleted after 30 days without activity." Today nothing deletes them; a lapsed guest is only locked out, and what it shared stays up with no owner able to remove it.

## Intent (2026-12-17)

- A guest idle past `GUEST_ACTIVITY_PERIOD` (30 days, klutch `Authorizer.kt`) has its account deleted.
- An account setting chooses whether its posts are left behind. By default they are deleted with it (revised 2026-12-21; the groups are in `data-deletion.md`).
- Certain content is deleted whatever the setting.

## At hand

- The promise appears in `web/view/registrationForm.kt` (guest intro) and `web/view/starConfigScreen.kt` (twice).
- Deleting an account, and what it leaves behind, is `data-deletion.md`; this bounty builds on it.
- `guest-restructure.md` lists the content an owner can't delete today.

## Questions

1. Which content goes whatever the setting? Recommendation: private and personal data (email, messages, feedback ties, sessions) always; comments, posts and media follow the setting.
2. Does the setting belong to guests only, or every account, applied whenever an account is deleted? Recommendation: every account, so one rule covers deletion by choice and by lapse.
3. Is the wording right once the setting exists? "Guest accounts are deleted after 30 days without activity; choose whether what you shared goes with it."
4. What runs the cleanup? Recommendation: a daily job on the server, like `SiteStatusDaemon`.

## Developed on the moon voyage, 2026-12-20

### What deleting the row does today

Two parts are proved by `StarDeletionTest`; the rest is read from each reference's `onDelete`.

| Shared by the guest | After the row is deleted |
|---|---|
| Events, locations, posts, galaxies | Stay, and name nobody (events and locations proved) |
| Comments | Go. Replies to them stay, and move to the top of the conversation as if they began it (proved) |
| Media, images, audio, musics, skills, offerings | Go |
| Anything sold, or a customer record | The database refuses the deletion |

### This does not match the intent

The setting was to default to off, so what a guest shared stays. Deleting the row takes their comments and media whatever the setting says. Two ways to keep what they shared:

1. **Delete the row**, after `starId` on comments, media, images and audio is changed to clear instead of cascade. A media's `starId` and `username` are required today, so every reader of them must allow for nobody.
2. **Empty the row**: keep it, and clear the username, tagline, description, image, email, token and sessions. Everything shared stays with an author who is nobody, and no table changes. The username needs a stand-in, since it is required and unique.

Recommendation: the first. It is honest: "deleted" means the row is gone. The change fits the fresh migrations, so now is the cheapest time for it.

### A first step that needs no decision

Most guests who lapse will have shared nothing. Deleting those keeps the promise for nearly everyone and touches no content:

- `StarTableDao.deleteLapsedGuests(before: Instant)`: guests with `activeAt` before it, and no row in any table that holds shared content.
- A daily pass in `TableDaemon`, beside `updateMapPriorities`, logging how many went.
- A failure on one guest must not stop the rest: one transaction each.

### Reefs

- A comment with replies that its author deletes by hand stays as "[deleted]" (`CommentTableDao.deleteComment`). A comment that goes with its account vanishes and its replies lose their place. The deletion should treat the two alike: empty the ones with replies first.
- A guest can found a galaxy, so a lapsed guest may leave one with no host. `delegate-galaxy-host.md` has the same problem.
- `reply_count` on a comment whose reply goes with an account: nothing I found lowers it.
- `activeAt` is refreshed at most once an hour by a request with a session. A guest with a page left open and no requests counts as idle.

### Question

5. **Answered 2026-12-21:** no, posts are deleted by default. Does what a lapsed guest shared stay by default, as decided on 2026-12-17? Recommendation: yes, by the first way above, and launch with the first step alone.

### Settled, 2026-12-21

The guest sweeper will be built, and the navigator and Leadline take it up together. This is its bounty.

## Sweep, 2026-12-21

1. 🍻 **The tables keep the promise**: posts, comments and media go with the star, on a nullable `starId` that the opt-out clears first. Image and audio rows stay, so their files can be found.
2. 🍻 **The plan**: the opt-out on the account, and one server function that carries out the plan in `data-deletion.md`. It first empties a comment that has replies by others, as `deleteComment` does, so they keep their place. It also deletes the S3 files of what goes, sparing an image that a Public record uses.
3. 🍻 **The sweeper**: a daily pass in `TableDaemon` that carries out the plan for guests idle past `GUEST_ACTIVITY_PERIOD`.
4. 🍻 **The deletion section** in the account's configuration, with the opt-out and the button.
5. 🍻 **The welcome view** after sign-up, in the sign-in dialog, with the opt-out for a guest. Onboarding shows none.
6. **Wording and tests**: the web and compose forms, and any tests the UI wants. The server's are done, in `AccountDeletionTest`.
