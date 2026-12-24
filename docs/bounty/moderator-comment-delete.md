# Moderator Comment Delete

Let an admin delete any comment, on a path of its own that tells the author their comment was removed.

## At hand

- Authors delete their own comments through `Api.Talk.DeleteComment` (guest restructure, 2026-12-17). A comment with replies stays as "[deleted]"; one without goes.
- The author check lives in `CommentTableDao.delete`; the moderator path would skip it.
- Notifying could ride the existing message or omni connection (`ConnectionService.notifyMessage`).

## Questions

1. How is the author told: a message in their inbox, a notice on next visit, or an email when they have one?
2. Does the notice carry the comment's text and a reason?
3. Should a moderator's removal read differently in the thread, such as "[removed]"?
