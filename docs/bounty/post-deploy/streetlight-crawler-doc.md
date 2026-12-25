# Streetlight Crawler Doc

A page of the site, in `SiteDoc`, that describes what our crawler gathers and how it behaves. Its readers are the people who run the websites it reads, and anyone who wonders where an event came from. The navigator called for it on 2026-12-25.

## What It Covers

- **What it reads**: the events pages of venues and event listings, about once a day.
- **What it gathers**: the title, date and times, description, image, cost, contact, and links to tickets and the event's page.
- **How it behaves**: it identifies itself as `Streetlight/1.0`, follows `robots.txt`, and links each event to its source.
- **What a host can choose**: none, partial or full. Partial takes a short description, and full takes all of it.
- **How to have something changed or removed**, with or without an account. This came out of the privacy policy, since it covers people who never shared anything with us themselves.

## At Hand

- `crawlerDescription` in `initDaemons.kt`, the text of the crawler's profile
- `parseOperationInfo` and the table of modes in `parseOnboarder.kt`, shown to a host setting up their events page

The three should agree, and the last two could link to the page. Each statement wants a check against the crawler's code before it is published.

A draft of the last part, not yet read by the navigator:

> If an event or location is yours and you would like it changed or removed, please tell us on the [Help & Feedback](/feedback) page.

Related: `crawler-work.md`, `parse-onboarder.md`, `streetlight-roles-doc.md`.
