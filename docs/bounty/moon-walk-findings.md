# Walk Findings, Ranked

Every finding of the Moon Walks of 2026-12-23, in one list, ranked by what a streetlighter would meet on launch day. Each links the report of the walk that found it, where the detail and the recommendation are. This is the bounty of fixes; the reports are records.

## Before the Launch

Things a newcomer meets in their first minutes, or that put stray content on the site.

1. **An empty post is accepted.** The post forge says "Looks good." on an empty form, and Post makes a blank medium: `MediaEdit.isValid` is always true. ([first post](logs/moon/walks/first-post/report.md)) *In the Moon Queue as a stash, 2026-12-24.*
2. **A visitor on an "Oops" page is stuck there.** The next screen adopts the leftover error shell. The "no shell found" error seen on the walk is harmless. ([smoke](logs/moon/walks/smoke/report.md)) *Fixed 2026-12-24, 46a032889.*
3. **Stand-in words on reachable pages.** "yer help" on the front desk's first tab, "hello Onboarder!" behind three home-page links, "yer roadmap", and headings "hello: Business", "Config:…", "CreatePost", "EventScout". ([placeholders](maiden-voyage/moon-placeholders.md))
4. **The settings, foundry, forge and a dozen more are titled "Streetlight | Streetlight".** Seen in every tab and shared link. With Link previews. ([smoke](logs/moon/walks/smoke/report.md))
5. **Posting an event lands on Home, the missing-fields message is out of sight, and the event page never says the date.** ([event](logs/moon/walks/event/report.md)) *The date is on the page, 2026-12-24. The landing on Home and the message's place are in the Moon Queue as a stash.*
6. **The dev server sends real email.** Agreed: a development build logs it. *Fixed 2026-12-24, 69fe36636.*

## Soon After

Real, but rare on day one, or only seen by admins.

7. **An emptied comment outlives its last reply**, a lone "[deleted]" in the thread. ([talk](logs/moon/walks/talk/report.md)) *In the Moon Queue as a stash, 2026-12-24.*
8. **A reported post shows the admin nothing of itself**, and links only to its galaxy. ([reports](logs/moon/walks/reports/report.md))
9. **Every account deletion ends in a 500 on logout** in the server log. ([account deletion](logs/moon/walks/account-deletion/report.md)) *Fixed 2026-12-24.*
10. **A guest's galaxy is left hostless** when the guest goes; a question of who may then claim it. ([galaxy](logs/moon/walks/galaxy/report.md)) *Settled 2026-12-24: a guest can no longer found a galaxy, in the foundry or the API.*
11. **The onboarder's Register copy invites the guest to carry on as one.** ([guest venue onboarding](logs/moon/walks/guest-venue-onboarding/report.md)) *Dropped 2026-12-24: the words are true of the account, and the page does not let a guest go on.*
12. **The venue name is the most cut cell of the Claims tab.** ([guest venue onboarding](logs/moon/walks/guest-venue-onboarding/report.md)) *Fixed 2026-12-24: the venue is the last cell, which has the room.*
13. **An author cannot remove their own medium.** With Removal. ([first post](logs/moon/walks/first-post/report.md))

17. **A claim's date outlives its host.** When a host's account is deleted, `host_id` goes to null but `hosted_at` stays; the Claims list hides the row, and the next claim writes a new date, so it is only stale data. Recommendation: clear `hosted_at` with the host in the account's deletion. ([re-walk](logs/moon/walks/smoke/rewalk.txt)) *Dropped 2026-12-24: only the claims list reads the date, and only for a place with a host.*

## Access

14. **Talk's controls and the post menu are not buttons** a keyboard can reach, or have no name for a screen reader. ([talk](logs/moon/walks/talk/report.md), [reports](logs/moon/walks/reports/report.md)) *The post menu's name is fixed, 7dc31311f; Talk's controls are buttons as of 2026-12-24.*

## Small

15. **The galaxy's tagline shows twice.** ([galaxy](logs/moon/walks/galaxy/report.md)) *Fixed 2026-12-24: the cell is gone from the galaxy's page.*
16. **The sandbox is public.** ([smoke](logs/moon/walks/smoke/report.md))

## Held Up

These held end to end, as designed: the guest's upgrade in the onboarder and the claim after it, a guest's claim refused through the API, the Claims and Reports tabs for admins only, a rolled kebab-case name from sign-up to profile, account deletion from the settings page, a first post, a first comment and reply, founding a galaxy, and posting an event.
