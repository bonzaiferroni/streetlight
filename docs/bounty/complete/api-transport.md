# API Transport

Split API interaction at the transport. The clients are written once in `model` against `ApiTransport`, and each platform supplies the HTTP.

## Shape

| Part | Where | Decision |
|---|---|---|
| `ApiTransport` | `kampfire.api` | `send(call)` for requests, uploads included as a form; `openEvents(path): Flow<String>` for SSE; `openSocket(path): ApiSocket` for sockets |
| `ApiSocket` | `kampfire.api` | An open text socket: `messages`, `send` (held until open), `close`. `MessageSocket<Received, Sent>` types it with JSON |
| `ApiCall` | `kampfire.api` | The endpoint, what was sent (POST body or id), the query `Parameters`, the path built from them, and the serializers. `param(queryParam)` reads a parameter back as its type |
| `getApi` / `postApi` | `kampfire.api` | Inline reified extensions on `ApiTransport` with the signatures of today's `FetchClient` methods, so call sites move unchanged |
| `TestTransport` | `kampfire.api` (commonMain) | Answers per endpoint, built with `answer(endpoint) { call -> … }`. An unanswered endpoint fails naming its path. POST bodies and answers round-trip through JSON |
| `ApiClient`, `FooClient` | `streetlight.model.io` | Concrete classes taking `ApiTransport`. The interfaces and `Browser` prefix go |
| Fixtures | `streetlight.model.testing` | `TestTransport` builder extensions holding the behavior of today's `TestFooClient`s |
| `WebTransport` | `streetlight.web.io` | `FetchClient` renamed, implementing `ApiTransport` over `fetch`, `EventSource` and `WebSocket`. Keeps its protobuf and CBOR `get` for `TransitClient` |
| `AppTransport` | `streetlight.compose.io` | Ktor client (CIO) with `HttpCookies`, `SSE` and `WebSockets`, taking its base URL |

## Streaming Calls

These used browser types and now go through the transport's primitives, so every call lives on `ApiClient`.

| Call | Client | Used by |
|---|---|---|
| `connectChat` | `MessageClient` | `ChatRoom` |
| `uploadImageBlob` | `UserClient` | `ImageEditor` |
| `connectTalkLog` | `TalkClient` | `TalkLog` |
| `connectOmniLog` | `OmniLogClient` (its only call) | `OmniClient` |
| `connectSpiritVision` | `PostClient` | `SpiritSocket` |

`TransitClient` takes `FetchClient` directly for GTFS protobuf and is not part of `ApiClient`; it stays web-only on `WebTransport`.

## Steps

1. kampfire: `ApiTransport`, `ApiCall`, wrappers, `PathBuilder` exposing its parameters, `TestTransport`.
2. model: `streetlight.model.io` with `ApiClient` and every client moved from web.
3. web: `WebTransport`, `webModule`, `locationAppModule`, and the streaming consumers rebuilt on `Flow` and `MessageSocket` (`SSEClient`, `SocketClient`, `WebChatSocket` retire).
4. web tests: `TestFooClient`s become fixtures over `TestTransport`. `TestApiClient` becomes `ApiClient(TestTransport { … })`, including in `jsPromo`.
5. compose: `AppTransport`, `ApiClient` in `appModule` with `http://localhost:8080`.
6. Compile kampfire, model, web (main, test, promo), server, compose.
7. Docs.

## Decisions

- Names: `ApiTransport`, with `WebTransport`, `AppTransport` and `TestTransport` after the web/app naming.
- Streaming lives on the transport (Q1), so the five browser-typed calls stay on their clients.
- `UserClient.uploadImageBlob` became `uploadImage(image, bytes, target)`, sending a form through `postForm`. `ImageEditor` reads the blob's bytes first.
- Event and socket messages are read with lenient JSON (`socketJson`, as `jsonConfig`) and sent with default `Json`, as before.
- `WebTransport` holds socket sends until the socket opens, so `SpiritSocket` sends its initial frame at once instead of in `onopen`.
- `SocketClient` (unused), `SSEClient` and `WebChatSocket` are removed; `OmniClient` and `TalkLog` collect the event `Flow` in their scope.
- web gains `ktor-http` for `HttpMethod`.
- `TestApiClient` is a function in `streetlight.model.testing` that answers every fixture's ordinary case, as the old defaults did, before the test's own answers.
- Chat's socket no longer replays its last 20 messages to a late collector; `ChatRoom` collects as soon as it connects.
- `AppTransport` takes its base URL; compose passes `http://localhost:8080`, the server's port in `application.yaml` (Q2).

## Progress

- [x] Step 1: kampfire compiles
- [x] Step 2: model compiles (jvm); clients converted by script, interface signatures kept with their KDoc
- [x] Step 3: web main compiles (js)
- [x] Step 4: web test and promo compile; seven fakes with behavior became `answerFoos` fixtures, the rest were all `TODO()` and are gone
- [x] Step 5: compose compiles
- [x] Step 6: kampfire, model (jvm, js, wasm, tests), web (jvm, js, test, promo), server (main, test), compose compile. web's `wasmJsMain/Main.kt` fails on a missing `kotlinx-browser` dependency, untouched by this bounty
- [x] Step 7: `streetlight.model.io.md` and `streetlight.model.testing.md` new; `streetlight.web.io.md` rewritten; `kampfire.md`, `compose.md`, `web.md` and the web package docs amended

## Open Questions

1. `AppTransport` keeps cookies in memory, so a sign-in lasts only until the app closes. A persistent cookie store is its own job.
2. Tests were compiled, not run. The streaming changes (SSE close on `pagehide`, held socket sends) are the parts worth a run.
