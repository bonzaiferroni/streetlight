# Reports

Make the "report" button work, and let a person stop messages they do not want. Both matter from the first day strangers arrive.

## At Hand

- `wirePostMenu.kt` shows "report" on other people's posts. It has no action. Comments, events, locations, media, messages and user pages have no such button.
- `Flag` (model) and `FlagTable` (server) exist: who reports, which record and type, and which policy. Nothing writes or reads them.
- The policies are stored, with `isReportable` on each. They are the natural list of reasons.
- `Messages.SendNew` delivers to any user by name. There is no way to block a sender. A guest account needs no email, so a person who is shut out can return in a minute.

## Shape: Reports

| Part | Does |
|---|---|
| `Api.Flags.Create` | Signed in. Takes the record, its type, a policy and an optional note. One report per person per record |
| `FlagTable.note` | The person's own words. New column, so it suits the fresh migrations |
| `reportDialog` | The reportable policies as choices, the note, and "Thank you. A person will look at this." |
| `Api.Flags.ReadOpen`, `Api.Flags.Resolve` | Admins only: the open reports with a link to each record, newest first, and a way to close one |
| A message to an admin | On each new report, until there are too many to read |

The button goes first on posts and comments, then on messages and user pages, then events and locations.

Taking the record down is a separate act, charted in `moderator-comment-delete.md` and `delete-event.md`. Locations, media and galaxies have no removal yet.

## Shape: Blocking

- `BlockTable`: who blocks, and whom. `Api.Stars.Block` and `Unblock`.
- A blocked person's new message is refused with the same words whatever the reason, so they are not told they are blocked: "This message could not be delivered."
- "Block" sits beside "Message" in the menu on a username, and in a chat.
- For launch, blocking covers messages alone. Hiding a blocked person's comments can follow.

## Questions

1. May signed-out visitors report? Recommendation: no, through Help & Feedback instead, which is open to them.
2. Should guests be able to start a chat (`Messages.SendNew`)? **Answered 2026-12-21:** yes. A guest account does as much as possible, and an interaction asks for registration only with a compelling reason. So blocking has to hold against a guest who returns under a new name.
3. Who reads reports: admins, or a galaxy's hosts for what is posted in it? Recommendation: admins at launch, hosts later.
