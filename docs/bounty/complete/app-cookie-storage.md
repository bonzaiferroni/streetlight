# App Cookie Storage

Keep the app's cookies across launches, and let the session cookie work against a plain `http` server.

## Shape

| Part | Where | Decision |
|---|---|---|
| `AppCookieStorage` | `streetlight.compose.io` | A Ktor `CookiesStorage` wrapping `AcceptAllCookiesStorage` for matching and expiry, writing each added cookie to a file and reading the file on first use |
| Saved form | JSON file | Each cookie as its request URL and `Set-Cookie` header. `Max-Age` becomes an absolute `Expires` on arrival, so a relaunch does not restart it. Expired cookies are dropped |
| Secure relaxing | `AppCookieStorage(relaxSecure)` | `AppTransport` sets it once from its base URL: `true` for `http://`. A relaxed storage clears `secure` on cookies it keeps |
| App files | `AppFiles.kt` (expect), `AppFiles.jvm.kt` | `readAppFile(name)` and `writeAppFile(name, text)` in the per-OS app-data directory, written owner-only where the file system has POSIX permissions |

## Steps

1. `AppFiles` expect and jvm actual.
2. `AppCookieStorage`.
3. `AppTransport` installs it.
4. Compile compose.
5. Docs.

## Decisions

- `AppCookieStorage` keeps its own list of saved cookies beside the wrapped storage, since `AcceptAllCookiesStorage` does not list what it holds. A saved cookie is replaced by one with the same name, domain and path, and dropped once expired, as a sign-out's cleared cookie is.
- The file is read on first use, inside a mutex, and rewritten whole on each added cookie.
- The `Set-Cookie` header round-trips the cookie's encoding, so the session token reads back as it arrived.
- Files: `$XDG_DATA_HOME/streetlight` (or `~/.local/share/streetlight`) on Linux, `~/Library/Application Support/Streetlight` on macOS, `%APPDATA%\Streetlight` on Windows. `cookies.json` is created `rw-------` on POSIX file systems.

## Progress

- [x] Steps 1–4: compose compiles
- [x] Step 5: `compose.md` amended

## Open Questions

1. The session token sits in a plain file guarded only by its permissions. An OS keychain would be safer, at the cost of a native dependency per platform.
