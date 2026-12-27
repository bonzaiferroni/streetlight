# Terms of Use

A document in `SiteDoc` that sets out the rules for using Streetlight, beside the privacy policy. Settled with the navigator on 2026-12-27, when the age requirement turned out to belong here.

## What It Holds

- **Age requirement**: an account is for people 17 or older. The sign-up form asks for it, for guests and registered accounts alike, and takes the person's word. The privacy policy keeps one line, on deleting the account of someone younger.

The rest of the outline is to be worked out in the same way as the privacy policy: the sections first, then one at a time in the doc roller.

## To Check

- The age is written in several places: `UserCreatorState.MINIMUM_AGE` on the site and in the app, and by hand in `minAgeToggle`.
- The policy says we delete the account of someone younger once we learn of it. Nothing in the code does this, so it is done by hand.
