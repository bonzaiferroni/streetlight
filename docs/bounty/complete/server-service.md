# Server Service

Gather the server's service functions in `streetlight.server.service`, rename `db.services` to `db.dao` as the home of daos and their utilities, and put image downloads behind a client. Points 3 and 6 of `image-touchup.md`.

## Map

| Package | Holds |
|---|---|
| `streetlight.server.service` | Functions on `DaoScope` or `DataScope` that carry out the server's work, in `FooService.kt` |
| `streetlight.server.db.dao` | Daos and the queries, aspects and utilities they use |

| Dao | Serves |
|---|---|
| `FooTableDao` | The one table `FooTable` |
| `FooDao` | The domain `Foo`, across the tables that support it, as `EarthDao` |

## Steps

1. 🍻 Bury `TaskService` and `QuestionService`, both prototypes.
2. 🍻 Move `db/services` to `db/dao` and rewrite its package and imports.
3. 🍻 Rename `SongTableService` to `SongDao` and `StarSessionService` to `StarSessionDao`.
4. 🍻 Move to `server.service`: everything in `db.datascope`; `CityService.kt` from `db.services`; `ContentService.kt` and `FeedService.kt` from `server.model`; `routes/DataScope.event.kt` as `EventService.kt`; `DaoScope.task.kt` as `TaskService.kt`.
5. 🍻 Move the image work to `server.service`: `checkImageAndStore`, `provisionImageAndStore`, `encodeImageAndStore`, `saveS3ImageFile` and `ImageProblem` in `ImageService.kt`; `encodeImage.kt`, with `detectFormatFromImage`.
6. 🍻 `ImageClient` in `server.model`, `HttpImageClient` in `external` from `downloadImage`, reached as `client.image`.
7. 🍻 Compile and run the server suite.
8. 🍻 Documents: `streetlight.server.db.dao.md` from `db.services`, a new `streetlight.server.service.md`, and the documents that name the old packages.

## Decisions

- `validateImage` takes a `RoutingContext`, so it stays in `routes`, at the foot of `serveUserHub.kt` beside the upload it is meant for, until point 5 of `image-touchup.md` settles it.
- The unused `logger` in `checkImageAndStore.kt` was dropped in the move.
- The facade paragraph of `streetlight.server.model.md` said `ClientFacade` takes defaulted parameters; it is resolved from the container, and `buildTestServer` takes the defaults. Corrected.
- `TestImageClient.download` is `TODO()`, as no test downloads an image.

## Aftermath

- 🍻 The files from `db.datascope` take the `FooService.kt` shape; `city.kt` merged into `CityService.kt`, `location.kt` became `LocationService.kt`, `AuthTokenUtility.kt` became `AuthTokenService.kt`.
- 🍻 `ConnectionService` and `OmniService` moved from `server.model` to `server.service`.
- 🍻 `resizeImage.kt`, the prototype encoder, buried with thanks.
- Server suite: 117 passed.
