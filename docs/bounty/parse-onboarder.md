# Parse Onboarder

After the design, the onboarder tells the host what the crawler can gather from their events page, shows what it has gathered, and lets them set `ParseMode` and the events url.

## Shape

- `GatherEventStatus` (model, sealed): `Url` (no events url), `Unchecked` (not yet crawled, or no link for the url), `Blocked(access, content, outcome)` (a link the crawler could not gather from), `Ready(outcome, events)` (complete or partial, with the last 10 events).
- `Api.Locations.ReadGatherStatus` (by `LocationId`), guarded on the host.
- `ParseConfig(locationId, eventsUrl, parseMode)` and `Api.Locations.UpdateParseConfig`, guarded on the host; a changed url clears `checkedFeedAt`.
- `ParseModeFocus(content, status)` and `FinishedStage` beside `NullLocation`.
- `parseOnboarder`: a permission section with a `dropMenu` over `ParseMode` and the events url, and a status section branching on the status, listing events when ready.

## Steps

1. 🍻 Model: `GatherEventStatus`, `ParseConfig`, endpoints, `ParseMode: Labeled`.
2. 🍻 Server: DAO status and parse config writes, routes.
3. 🍻 Web: client, test client.
4. 🍻 `LocationOnboarder`: a designed `LocationConfigContent` focus is promoted to `ParseModeFocus` by reading its status; `submitParseConfig` advances to `FinishedStage` when nothing changed, else saves and reads the config again.
5. 🍻 `parseOnboarder` view and the focus branches.
6. 🍻 Compile: `:web:compileKotlinJs`, `:web:compileTestKotlinJs`, `:server:compileKotlin` clean.

## Decisions

- `ParseModeFocus` is set by `focusParseMode`, called from `submitDesign` and from `resumeHosted` for a designed location; the hosted list holds its own selection and calls `resumeHosted`.
- `Blocked` carries `LinkAccess` and `LinkContent` besides the outcome, since a robots block or an off-schema page is what the host needs to hear.
- "Last 10 events" are the location's events by `createdAt`, newest first.
- `submitParseConfig` saves a change, then advances to `FinishedStage`; the host sees the status and changes it later on their dashboard.
- The status looks up the link by the normalized events url, as the crawler stores it.

- `parseMode` is nullable on `LocationTable` and `LocationConfig`, `null` meaning no permission set. The feed query reads a null mode only without a host, as Partial. A hosted location resumes at the parse stage until its mode is set. No migration: production is rebuilt on the next deploy. The dev database was altered and every mode nulled (2026-10-17).

## Upcoming

- The gather status and parse config on the host's dashboard, in `docs/bounty/dashboard.md`.
