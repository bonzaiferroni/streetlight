# Delete Event

Let a host delete their event. From `guest-restructure.md`, 2026-12-17.

## At hand

- The server serves `Api.Events.Delete` (`routes/serveEvents.kt`), a `DeleteEndpoint<EventId>`; `EventTableDao.deleteEvent` lets the host or an admin delete.
- No client calls it, and neither client transport (`WebTransport`, `AppTransport`) sends a delete. Talk uses post endpoints for the same job.
- Deleting cascades to the event's feed posts (`PostTable.eventId`), song requests (`RequestTable`) and lights (`EntityStarTable`).
- The host edits an event on `web/view/eventUpdaterScreen.kt`, under its "edit" tab.

## Proposal

- `Api.Events.Delete` becomes `PostEndpoint<EventId, Boolean>`, served with `postApi`.
- New: `EventClient.deleteEvent`, `EventEditor.deleteEvent`.
- `eventUpdaterScreen` gains a "delete event" `safetyButton` below Save.

## Questions

1. Where does the host land after deleting: the location's page, or their dashboard?
2. Should the cascade take the event's feed posts, or should they stay, pointing nowhere?
3. Should people who lit the event or requested songs be told?
