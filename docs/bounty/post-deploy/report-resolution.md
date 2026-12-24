# Report Resolution

Resolve reports in bonvoya, the navigator and Leadline together, in a corner of its own.

## At Hand

- `Api.Flags.Create` keeps one report per streetlighter per record, with a policy and an optional note (`FlagTable`).
- Reading reports (Reports, item 3) gives admins `Api.Flags.ReadOpen` and `Resolve`.
- Streetlight has no sender for a message from the site itself: every message names a star. Telling a reporter how their report ended needs a site star, a site notice, or an email.

## Open

- What the corner shows: each open report, the record it names, and its policy and note.
- What resolving can do: close it, hide or remove the record, warn or suspend the author.
- Whether the reporter hears back, and by which of the three ways.
