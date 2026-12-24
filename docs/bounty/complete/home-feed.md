# Home Feed

Give `HomeView` the home feed: a `HomeModel` reads `HomeContent` and the view lists each entity's thumbnail and label. Nothing is clickable yet.

## Shape

| Part | Decision |
|---|---|
| Naming | A route's view model is `FooModel`, beside `FooView`. Amended in `compose.md` |
| `HomeModel` | Takes `ApiClient`, reads `HomeContent` in `init`, and holds the feed's entities, whether it is loading, and a problem's message |
| `HomeView` | A `LazyColumn` of the entities, each a thumbnail and its `label`, with a line while loading or on a problem |
| Images | Coil 3, bumped to 3.6.3. A mapper resolves a relative `Url` against the server's URL |
| `AppConfig` | Holds the server's URL in Koin, read by `AppTransport` and the image loader |
| Removed | `EventFeed`, `EventFeedRoute`, `EventFeedView` |

## Steps

1. Catalog: Coil to 3.6.3; compose depends on `coil-compose` and `coil-network-ktor3`.
2. `AppConfig` in `appModule`; `AppTransport` reads it.
3. Image loader in `App()` with the relative URL mapper.
4. `HomeModel` and `HomeView`; remove the `EventFeed` set.
5. Compile compose.
6. Docs.

## Decisions

- A view's model is its context parameter `model`, after `docs/kotlin-style.md`, which names a variable for the noun of its type.
- The image loader is set in `App()` inside Koin, reading `AppConfig`. Its mapper takes kampfire's `Url`, so a view passes `image.thumb ?: image.url` as is.
- `HomeView` shows the loading or problem line in place of the list, and drops its `Portal` context, which nothing reads now.
- Coil 3.6.3 also reaches `pondui`, which is in the hold.

## Progress

- [x] Steps 1–5: compose compiles
- [x] Step 6: `compose.md` amended

## Open Questions
