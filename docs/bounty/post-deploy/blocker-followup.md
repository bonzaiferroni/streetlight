# Blocker Followup

Round out blocking once Streetlight is live and we see how it is used.

## At Hand

- `BlockTable` keys on the pair. `Api.Stars.Block` and `Unblock` take a username.
- A blocked sender's new chat or reply is refused with "This message could not be delivered."
- "Block" sits in the menu on a username. Block and Unblock sit in a chat's header, read from `ChatPreview.isBlocked`.

## Open

- A list of blocks in account settings, to unblock someone ye've never chatted with.
- Hiding a blocked streetlighter's comments from the blocker.
- Whether "Block" in the menu on a username should know it has already blocked them, and offer Unblock.
- Whether a guest who is blocked can return under a new name, and what holds against it.
