---
name: parser-roadmap
description: "Crawler roadmap and where build work stands - see docs/bounty/crawler-work.md for the stage/bump flow"
metadata:
  node_type: memory
  type: project
  originSessionId: dcb09653-1d87-4670-90a0-9712526c37bc
  modified: 2026-09-29T17:37:48.504Z
---

The navigator's roadmap for the crawler (renamed from ParseDaemon on 2026-09-27), in order:

1. ✅ **Location spawner** (2026-09-26): `LocationSpawner` resolves each event's location text through OSM.
2. ✅ **General feed source** (2026-09-26): sealed `EventFeed` (`LocationEventFeed`, `GeneralEventFeed`), read by one `crawlEventFeed`.
3. ✅ **Location url source** (2026-09-28): `LocationLead`, submitted from the scout view (admins only for now).
4. ✅ **Event url source** (2026-09-28): `EventLead`. Also `EventScan` (a general feed read once).

Still open for leads: follow-up to the submitting star (notification), telling users about refused leads, a robots check at submission, `needsReview` on created locations once review rigging is reworked, production migrations (lead table etc.).

The build-by-build crawler workflow (bump, stage, run, analyze, lessons), its staging SQL, build history and open leads live in `docs/bounty/crawler-work.md` (renamed from crawler-build-analytics.md on 2026-09-29). Read it before any crawler stage or bump. As of 2026-09-29, V30 is staged (Meetup Denver feed, Plains Conservation Center). Leads can carry browser-provided html via tools/leadExtension.

The navigator decided on 2026-09-27 against a general "lead" classifier: Streetlight is curated, and the crawler's strength is knowing the page kind up front. Each kind of source gets its own `Crawler.crawl…` service function.

**Why:** the crawler's paced, robots-respecting pipeline becomes the single path for all parsing.

**How to apply:** hold to the General Model rule in `daemon/src/main/kotlin/streetlight/server/daemon/crawler/README.md`; JSON-LD supplements the LM, never replaces it. Related: [[next-session-header-and-tests]].
