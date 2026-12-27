# Known Issues

Our collection of smaller issues, added to as they turn up. Several that meet in one place may point to a deeper fix. It began with the Moon Walks of 2026-12-23, ranked by what a streetlighter would meet on launch day, and those link the report of the walk that found them. An issue that belongs to one package may also stand under Known Issues in its README.

## Before the Launch

Things a newcomer meets in their first minutes, or that put stray content on the site.

1. **An empty post is accepted.** The post forge says "Looks good." on an empty form, and Post makes a blank medium: `MediaEdit.isValid` is always true. ([first post](logs/moon/walks/first-post/report.md)) *Fixed 2026-12-25, 7a979bb58.*
2. **A visitor on an "Oops" page is stuck there.** The next screen adopts the leftover error shell. The "no shell found" error seen on the walk is harmless. ([smoke](logs/moon/walks/smoke/report.md)) *Fixed 2026-12-24, 46a032889.*
3. **Stand-in words on reachable pages.** "yer help" on the front desk's first tab, "hello Onboarder!" behind three home-page links, "yer roadmap", and headings "hello: Business", "Config:…", "CreatePost", "EventScout". ([placeholders](maiden-voyage/moon-placeholders.md))
4. **The settings, foundry, forge and a dozen more are titled "Streetlight | Streetlight".** Seen in every tab and shared link. With Link previews. ([smoke](logs/moon/walks/smoke/report.md))
5. **Posting an event lands on Home, the missing-fields message is out of sight, and the event page never says the date.** ([event](logs/moon/walks/event/report.md)) *The date is on the page, 2026-12-24. The rest is fixed 2026-12-25, 9883ed093.*
6. **The dev server sends real email.** Agreed: a development build logs it. *Fixed 2026-12-24, 69fe36636.*

## Soon After

Real, but rare on day one, or only seen by admins.

7. **An emptied comment outlives its last reply**, a lone "[deleted]" in the thread. ([talk](logs/moon/walks/talk/report.md)) *Dropped 2026-12-25: a leftover "[deleted]" is no issue.*
8. **A reported post shows the admin nothing of itself**, and links only to its galaxy. ([reports](logs/moon/walks/reports/report.md))
9. **Every account deletion ends in a 500 on logout** in the server log. ([account deletion](logs/moon/walks/account-deletion/report.md)) *Fixed 2026-12-24.*
10. **A guest's galaxy is left hostless** when the guest goes; a question of who may then claim it. ([galaxy](logs/moon/walks/galaxy/report.md)) *Settled 2026-12-24: a guest can no longer found a galaxy, in the foundry or the API.*
11. **The onboarder's Register copy invites the guest to carry on as one.** ([guest venue onboarding](logs/moon/walks/guest-venue-onboarding/report.md)) *Dropped 2026-12-24: the words are true of the account, and the page does not let a guest go on.*
12. **The venue name is the most cut cell of the Claims tab.** ([guest venue onboarding](logs/moon/walks/guest-venue-onboarding/report.md)) *Fixed 2026-12-24: the venue is the last cell, which has the room.*
13. **An author cannot remove their own medium.** With Removal. ([first post](logs/moon/walks/first-post/report.md)) Nor can they edit it: the link in `wirePostMenu.kt` is commented out, and `Screen.MediaUpdate` parses an id where `MediaUpdateRoute` looks the post up by slug, so every address of the edit page ends in Oops. Seen 2026-12-24.

17. **A claim's date outlives its host.** When a host's account is deleted, `host_id` goes to null but `hosted_at` stays; the Claims list hides the row, and the next claim writes a new date, so it is only stale data. Recommendation: clear `hosted_at` with the host in the account's deletion. ([re-walk](logs/moon/walks/smoke/rewalk.txt)) *Dropped 2026-12-24: only the claims list reads the date, and only for a place with a host.*

18. **The event form's time fields spill past its card on a phone.** Start time, end time and date sit in one row that does not wrap, 390 px wide. *Fixed 2026-12-25, 83cbe0d09.*
19. **A Link post has nowhere to put its link.** The post forge offers Text, Image, Link and Audio, but `mediaForm` shows a field of its own only for Audio, so `MediaEdit.url` cannot be set for a link. *A known issue of `streetlight.web.view`, 2026-12-25.*
20. **The event scout never offers the events already on Streetlight.** Its search says "The event may already be on Streetlight", but nothing sets `EventScoutState.queryEvents`, so the list is always empty. *A known issue of `streetlight.web.model`, 2026-12-25.*
21. **A malformed address answers 500 where 400 would fit**: a wrong id, `limit=x`, a broken escape. Nobody meets it by using the site, but each one logs a long trace, which could hide a real failure. `getIdOrThrow` and `readParam` in `klutch` could throw `BadRequestException`. Seen 2026-12-24.
22. **`EditSkill` accepts a skill with no name.** Seen 2026-12-24.
23. **Create Post shows in a galaxy that will refuse the visitor.** Where only hosts may post, anyone can write a whole post before the galaxy turns it down. `createPostMenu` could read `postPermission`, or say who may post. *A known issue of `streetlight.web.component`, 2026-12-25.*
24. **A refused event is posted twice.** `EventScout.post` saves a new event before it posts it to the galaxy. When the galaxy refuses, pressing Post again creates a second one, as `EventEditor` does not keep the new `eventId`. Seen in the code. *A known issue of `streetlight.web.model`, 2026-12-25.*

## Access

14. **Talk's controls and the post menu are not buttons** a keyboard can reach, or have no name for a screen reader. ([talk](logs/moon/walks/talk/report.md), [reports](logs/moon/walks/reports/report.md)) *The post menu's name is fixed, 7dc31311f; Talk's controls are buttons as of 2026-12-24.*

## Small

15. **The galaxy's tagline shows twice.** ([galaxy](logs/moon/walks/galaxy/report.md)) *Fixed 2026-12-24: the cell is gone from the galaxy's page.*
16. **The sandbox is public.** ([smoke](logs/moon/walks/smoke/report.md))

## Privacy

Kept from the work on the privacy policy, finished 2026-12-27.

25. **Fonts and scripts come from outside services.** Google Fonts, jsDelivr and Cloudflare each see a visitor's IP address. We could serve these files ourselves, and strike most of the policy's list of services. After the launch.
26. **The policy does not say what happens to information if Streetlight is sold or merged.** Other policies do. Streetlight does not stand to be, but the navigator is keeping the idea in mind.
27. **Spirit Vision is not in the policy.** While it is on, the center of the map a person is looking at is sent to others looking within 50 km, and never stored. The server still serves it, but nothing in the web app was found to turn it on. The policy needs a line on it before anything does.

## Held Up

These held end to end, as designed: the guest's upgrade in the onboarder and the claim after it, a guest's claim refused through the API, the Claims and Reports tabs for admins only, a rolled kebab-case name from sign-up to profile, account deletion from the settings page, a first post, a first comment and reply, founding a galaxy, and posting an event.
