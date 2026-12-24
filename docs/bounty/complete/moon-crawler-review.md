# Crawler Review

*In a stash, 2026-12-23: moon: Crawler locations skip review.*

A location the crawler creates is still sent for human review. `createLocation` was changed on 2026-12-20 so the crawler's locations skip it, but the change covers only half of the rule.

## The Gremlin

`server/src/main/kotlin/streetlight/server/service/LocationService.kt`, in `createLocation`:

```kotlin
val isNewScout = star.scoutLevel == 0 && star.accountType != AccountType.Daemon
if (preparedEdit.needsReview || isNewScout) {
    createEditTask(editLogId)
}
```

`isNewScout` leaves daemons out. `LocationEdit.needsReview` does not know who is asking: it is true when a location lacks an image, a website, or a description of at least 100 characters. A location the crawler takes from the map nearly always lacks one of them.

## Why It Is Quiet

`createEditTask` asks a reviewer with `scoutLevel` 1 or more, and nobody has one: nothing in the source raises it, and no star in the dev database has it. No task is made for anyone, the crawler or a new scout. The day a reviewer exists, every venue the crawler finds lands on their list.

## The Fix

```kotlin
val wantsReview = preparedEdit.needsReview || star.scoutLevel == 0
if (wantsReview && star.accountType != AccountType.Daemon) {
    createEditTask(editLogId)
}
```

The KDoc of `createLocation` then reads: "The edit is sent for review when it asks for one or the caller is a new scout, unless the caller is a daemon."

## The Test

Fails today, and is ready for `DaemonIdentityTest`:

```kotlin
    @Test
    fun `a location the crawler creates is not sent for review`() = runTest {
        with(server) {
            seedCity()
            val crawlerId = raiseCrawler()
            val reviewerId = registerStar()
            transaction { StarTable.update({ StarTable.id.eq(reviewerId.value) }) { it[scoutLevel] = 1 } }

            createLocation(crawlerId, locationEdit("Mercury Cafe"), isImageRequired = false).toDataOrThrow()

            assertEquals(0, taskCount(), "no reviewer should be asked to review the crawler's location")
        }
    }

private fun taskCount() = transaction { TaskTable.selectAll().count().toInt() }
```

It needs the imports `org.jetbrains.exposed.v1.jdbc.update` and `streetlight.server.db.tables.TaskTable`.

## Related

`post-review.md` asks whether reviews are wanted at all. If they are removed, this goes with them.
