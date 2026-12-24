# Data Deletion

A way for an account to delete what it has shared, piece by piece, and to delete itself entirely. To be in place before we publish.

`guest-restructure.md` finds where single items cannot be deleted. This bounty holds the account as a whole, and what is left behind by any deletion.

## The promise

- `web/.../shell/privacyPolicyShell.kt`: "We provide functionality to help you keep track of what information you share and easily remove it." Only posts can be removed today.
- `doc-promises.md` records "remove it entirely", which left the policy in `47e3bd3c5`.

## Decided 2026-12-21

What goes when an account is deleted, by its owner or by the guest sweeper:

| Group | Holds | Fate |
|---|---|---|
| Private | Profile, email, sessions, settings, lights and marks | Deleted |
| Personal | Music, skills, offerings, and a seller's payments and customers | Deleted, by the rules under Songs and music |
| Public | Events, locations and galaxies, and messages in another's inbox | Stay, and name nobody |
| Posts | Posts, comments and media | Deleted, unless the user opts to leave them, under the name "Someone" |

We tell people that their data is deleted, and keeping that promise matters more than a conversation holding together. 
Every account has this deletion plan from the moment it is created. The opt-out is its only setting. The plan can be carried out at any time, by the 30 day timeout of a guest or by the user.

The opt-out is offered in two places:

- A welcome view, shown after sign-up. It carries the opt-out for a guest.
- An account deletion section in the account's configuration, with the opt-out and the button that carries out the plan at once.

The opt-out is `sweepPostsOnDelete`, `true` by default, so it matches a checkbox reading "Delete my posts with my account". A "more info" link beside it leads to the policy.

This is one bounty with the guest sweeper, and `auto-delete-guest.md` holds its sweep. It settles question 1.

## At hand

There is no endpoint that deletes an account. Deleting a `Star` row would do this, by each reference's `onDelete`:

| Effect | Tables |
|---|---|
| Deleted with it | `Comment`, `Media`, `Image`, `Audio`, `Music`, `Skill`, `Performer`, `Offering`, `Seller`, `Device`, `Session`, `AuthToken`, `Task`, `Flag`, `GalaxyHost`, `ChatStar`, lights and marks |
| Kept without an owner | `Post`, `Event`, `Location`, `Galaxy`, `Message`, `Feedback`, `Bug`, `Lead`, `EditLog`, `Song`, and `Payment` as buyer |
| Refused by the database | `Payment` as seller and `Customer`, which name no `onDelete` |

- **Songs**: a song is an attribution and stays, unless the deletion leaves it with no music. See Songs and music.
- The same trigger clears the username copied to posts, events, locations and feedback, so those name nobody after.
- **Files**: deleting an `Image` or `Audio` row leaves its file public in S3. `S3BlobClient.delete` exists and nothing calls it.
- **Galaxies**: a galaxy whose only host leaves has nobody to run it. See `delegate-galaxy-host.md`.
- **Agents**: an account's agents are deleted with it, by `StarTable.humanId`, each with the effects above.
- **`BouncedEmailTable`**: holds addresses with no reference to a star, so none go with the account.
- **Outside the database**: Stripe's account for a seller, database dumps, and logs.

## Songs and music

A song is an attribution, and most songs belong to no Streetlighter, such as Amazing Grace by John Newton. A song is not the account's data, and is not deleted with it.

* The star's musics, and their tracks, are deleted.
* A song that other stars' musics are of stays. Its `starId` is cleared when it was the deleted star's.
* A song left with no music by the deletion is deleted too. The songs of the star's musics, and those with its `starId`, are gathered before the star is deleted, and checked after.
* A fork of the star's music by another star stays, with its `originId` cleared.
* The user is told all of this before they confirm, and the privacy policy states it.

## Questions

1. What goes with the account, and what stays without an owner? `guest-restructure.md` question 4 asks the same, and is settled here.
2. At once, or after a period to change one's mind? Recommendation: at once for a guest, and after a few days for a registered account, with an email.
3. **Answered 2026-12-21:** nothing. We are the messenger, not the ledger, and the seller's Stripe account holds it all; an open invoice is left to run. What do we keep of payments? Sellers and buyers may need the record, and the law may ask for it. This needs looking up before it is decided.
4. How long do deleted records live on in dumps? Recommendation: state the period in the policy.
5. An original song kept after its star is deleted still holds the `artist` name they gave. Does it stay?
