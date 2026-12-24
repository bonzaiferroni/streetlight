# Location Review System

Locations have a human review process that was begun and never finished. The crawler came later, and its locations will be reviewed by us on a regular basis. Decide whether the review process we have is still wanted, or whether the review of locations should become part of bonvoya.

## As it stands

- `createLocation` asks for a review when a location lacks an image, a website, or a description of 100 characters, or when its scout is new. A daemon's location, the crawler's, is never sent.
- `createEditTask` makes one task, for the scout of `scoutLevel` 1 or more who has waited longest. Nothing raises a scout's level, so there are no reviewers, and the dev database holds no tasks.
- Only a new location is sent. Updates are not, nor are events: `EventService` imports `createEditTask` and never calls it.
- `Api.Tasks.CompleteTask` accepts a decision and does nothing with it.
- The task list is commented out of `starOverview.kt`, so a reviewer would not see their tasks. `taskContent.kt` draws one.
- A location is public at once. A review would follow it, not hold it back.

## Options

1. **Remove it.** The tasks, the quorum and `scoutLevel` go, unless `post-review.md` wants them.
2. **Move it to bonvoya.** We review new locations together: each comes up as an item with its page, its source and what it lacks, and the navigator passes, fixes or removes it. It suits the regular check of what the crawler finds.
3. **Finish it.** Scouts review each other's locations on the site, which needs a crowd of them first.

Recommendation: 2, with 1 for what it leaves unused. A crowd of scouts can bring back 3.

## Questions

- Which locations come up: all the crawler makes, or those from people too?
- What marks a location as reviewed, so that it comes up once? Nothing records it now.
- Bonvoya works on the dev database. How would it reach the locations in production?
- Do events want the same check?

## Related

- `post-review.md` asks the same of posts, and shares the tasks and the quorum. Decide them together.
- `server/src/main/kotlin/streetlight/server/service/TaskService.kt`
- `server/src/main/kotlin/streetlight/server/service/LocationService.kt`
- `server/src/main/kotlin/streetlight/server/routes/serveTasks.kt`
