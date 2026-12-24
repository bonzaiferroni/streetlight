---
name: kotlin-js-ic-stale-mangled-names
description: "Stale Kotlin/JS incremental cache after a value class changes: \"_k$ is not a function\", klib \"Cannot deserialize inline function\", or silent wrong behavior; clean fixes it"
metadata:
  node_type: memory
  type: project
  originSessionId: f1f8eab5-0b9d-4d3a-8ec1-a0d0cd83aa4b
  modified: 2026-09-24T11:59:52.074Z
---

A dev-build runtime error like `foo.copy$default_jkz4uy_k$ is not a function` comes from the Kotlin/JS IR incremental cache (dev binaries only, per-module output) keeping a stale compiled fragment whose mangled name no longer matches the module that defines it. Seen 2026-09-24 in LocationEditor after CityId's underlying type changed Int→Uuid (theory, not proven). Upstream family: KT-63207, KT-61795.

**Why:** the navigator decided to keep `kotlin.incremental.js.ir` enabled for faster dev builds; production builds are unaffected.
**How to apply:** when this error (or other odd build failures) appears, suggest a clean before hunting code; expect it after changing a value/data class signature. Compare the mangled name in streetlight-web.js vs streetlight-model.js under web/build/compileSync to confirm.

Second form, at compile time (2026-10-15, Kotlin 2.4.20): `:koala:compileKotlinJs` internal error "Cannot deserialize inline function from a non-Kotlin library ... KlibIcDeserializedContainerSource" (inline `readIsland`). This is the klib IC cache in `<module>/build/kotlin/compileKotlinJs`, not `build/klib/cache`; clearing klib/cache does not fix it. Fix: `./gradlew --stop`, delete that dir (or `:koala:clean`). Durable option offered: `kotlin.incremental.js.klib=false`.

Third form, silent (2026-11-10): after `SectionId` changed from `value class SectionId(val name: String)` to wrap a `Uuid`, `LyricLines.kt`, whose source did not change, kept its old compiled fragment in the dev bundle: `element.name_1` and `===` on section ids. No error at all; melody lyrics just came out empty in the browser, while the same code passed on `:model:jvmTest` and `:model:jsBrowserTest`. Confirms the 2026-09-24 theory. Fastest check: fetch the dev chunk from `localhost:8080/js/streetlight/dev/` and read the compiled function for the old field name. So after changing a value class's underlying type or property, tell the navigator to clean (`./gradlew --stop`, then `:model:clean :web:clean`) before debugging behavior that the code does not explain.

Upstream status (checked 2026-11-10 via YouTrack's public API): KT-63207 and KT-61795 are Fixed (2023) and are not this bug. The live match for the mechanism is KT-90784, "K/JS IC: stale cached code for when expressions is reused after enum entry reorder": the dev-executable link's per-file cache does not mark a dependent file dirty. State Planned, reproduced by JetBrains, affects 1.9.25 through 2.5.0-Beta2. No issue found for the value class variant. Its noted workaround is `kotlin.incremental.js.ir=false`.

Seen again 2026-12-24, on each edit of `RouteScope.kt`: `./gradlew :koala:cleanCompileKotlinJs` clears it, with no `--stop` needed.
