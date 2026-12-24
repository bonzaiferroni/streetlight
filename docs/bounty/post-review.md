# Post Review

Reviews of a newcomer's posts in a galaxy were begun in June 2026 and never finished. Decide whether we want them, then finish or remove them. Split from `gremsweep-PostTableDao.md`.

## The intent, as the history tells it

- A galaxy's founder first chose between "User posts appear immediately" and "User posts appear after reviewed" (`ReviewMode`).
- On 2026-06-15 (`131296b85`, server `689f80b`) `reviewCount` replaced it, with a default of 3. A user's posts in a galaxy wait for review until that many of theirs there are live, and from then on they post freely. A host's posts are live at once.
- On 2026-06-22 (`eaa2ec74d`) `Quorum` came in: a question about a record, decided by its reviewers. One of its questions is `ValidPost`. `TaskTable` followed the next day, to ask a star for a review.
- Guest accounts came in the same day as `reviewCount`. Hints left in `GalaxyForm.kt:180-183` say "You can choose to review posts before they appear in the feed" and "Posts from users who are not signed in will always need review". Nothing shows them.

## As it stands

- `PostTableDao.getInitialContentStatus` stores a newcomer's post as `Reviewing`.
- Nothing reads the status, so the post shows in every feed at once.
- Nothing sets a post `Live` after it is made, so a newcomer never reaches the count.
- The review count field is commented out of the galaxy form (`GalaxyForm.kt:163`), so every galaxy has 3.
- Nothing creates a `Quorum`. Edits do create tasks (`TaskService.createEditTask`), but `Tasks.CompleteTask` does nothing with the answer, and the task list is commented out of `starOverview.kt:57`.
- `Moderating` and `Removed` are unused.
- The privacy policy says a moderator reviews posts by signed-out users (`privacyPolicyShell.kt:81`).
- In the dev database all 37 posts are live, so no waiting post can be seen there yet.

## If we finish it

- A waiting post shows only to its author, marked as waiting, and to the galaxy's hosts. Every read of posts follows this: feeds, the map, search, the star's page, and event and post counts.
- A host sees what waits, and approves or declines it.
- The founder sets the review count, with 0 for none.
- Posts stored as `Reviewing` before then are made live first, or they vanish from the feeds.

## Questions

1. Do we want review before publishing at all? Recommendation: yes, as the founder's choice and off by default, since a small community gains more from posts appearing at once.
2. Who reviews: the galaxy's hosts, or scouts by quorum? Recommendation: hosts. The quorum can wait for a crowd that needs it.

- The post menu's "report" button (`web/interop/wirePostMenu.kt`) does nothing when pressed; wire it to whatever review this bounty settles on.
