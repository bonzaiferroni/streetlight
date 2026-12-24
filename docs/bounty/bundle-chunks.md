# Script Chunks: Lazy-Loaded Route Code for Streetlight

## Goal

Keep some views out of `web.js` and load them on demand when their route is visited, while they share **one runtime** with the main bundle. That means the same `Portal`, the same coroutine machinery, and working `is` checks.

## Courses Considered

| Course | Verdict |
| --- | --- |
| Standalone bundles (the passwordReset rigging) loaded as separate scripts | Works today, but each bundle carries its own stdlib, koala, and kampfire. Types, singletons, and `Job` keys don't cross. Needs a hand-built seam (see the fallback section). |
| Dynamic `import()` of npm packages | Works with webpack out of the box, but splits npm JS only. Our Kotlin views stay in the main bundle. Still useful for heavy libraries like CodeMirror. |
| **Per-file granularity plus `import()` of our own Kotlin** | **The heading to test.** True code splitting within one compilation, with a shared runtime. |

## How the Per-File Course Works

1. **The compiler emits one ES module per Kotlin file** when we set `per-file` granularity, with `es2015` or later as the target.
2. **Webpack cuts a chunk** wherever it sees a literal `import('./some-file.mjs')`. That file, plus anything only it reaches, goes into a lazy chunk. Shared code stays in `web.js`.
3. **At runtime**, the first `import()` call makes webpack's loader append a `<script>` to `<head>`. The chunk registers itself, the promise resolves, and the tag is removed. Later calls resolve from memory, and across sessions the browser's HTTP cache serves the file.
4. **Only designated files split.** Everything not behind an `import()` stays in the main bundle. Webpack's default `splitChunks` may also emit a small shared chunk for code used by two or more lazy chunks but not by the main bundle.

### The cardinal rule

The main bundle must **never reference the lazy file's code directly**. Under per-file output, any Kotlin reference becomes a static `import`, and webpack folds the file back into `web.js`. The only link is the `import()` string, or Seskar's `@Lazy` (see below).

## Two Ways to Rig It

### A. Seskar `@Lazy` (try first)

[Seskar](https://github.com/turansky/seskar) is a Gradle plugin by Victor Turansky, the kotlin-wrappers maintainer. Its `@Lazy` puts a function in a separate JS chunk that loads the first time the function is called. It handles the `import()` plumbing for us.

```kotlin
// build.gradle.kts
plugins {
    id("io.github.turansky.seskar") version "<latest>"
}

sourceSets {
    jsMain {
        dependencies {
            implementation(kotlinWrappers.js)
        }
    }
}
```

```kotlin
// EventEditorRoute.kt, alone in its own file
import js.lazy.Lazy
import js.lazy.LazyFunction

@Lazy
val inflateEventEditor = LazyFunction<View> {
    // build the view; one runtime, so Portal, scopes, etc. work normally
}
```

Notes:

- Requires `es2015` and `per-file`.
- The README badge shows Kotlin 2.4.21 with Seskar 4.66.0. **We're on 2.4.10**, so check which Seskar version matches, or bump Kotlin.
- **One `@Lazy` per file**, a consequence of per-file output.
- kotlin-wrappers ships a **webpack** example, [`react-lazy-modules-webpack`](https://github.com/JetBrains/kotlin-wrappers/tree/master/examples/react-lazy-modules-webpack). Read it first, since our pipeline is webpack and kfc-plugins has moved to Vite.
- Check how `LazyFunction` takes arguments, for example how a `RouteInflator` gets passed in. The README only shows a no-argument example.

### B. Hand-rolled `import()`

```kotlin
// EventEditorRoute.kt
@file:JsFileName("event-editor-route")
package streetlight.web.routes

@JsExport
fun inflateEventEditor(inflator: RouteInflator): View {
    // written as routes are today
}
```

```kotlin
// main side: refers to the route only by string
private external interface EventEditorChunk {
    fun inflateEventEditor(inflator: RouteInflator): View
}

private suspend fun eventEditorChunk(): EventEditorChunk =
    js("import('./event-editor-route.mjs')")
        .unsafeCast<Promise<EventEditorChunk>>()
        .await()

object EventEditorRoute : RouteScope {
    override suspend fun RouteInflator.inflate(): View =
        eventEditorChunk().inflateEventEditor(this)
}
```

- `@JsFileName` sets the compiled file's name, and works only under `per-file`.
- Expect "non-exportable type" warnings for `RouteInflator` and `View`. They're harmless, since it's one runtime.
- `@JsExport` can't take `suspend` functions. Export a plain function, and return a `Promise` if one is needed.
- The `import()` path is relative to wherever the **calling** file lands in the output. `@JsFileName` fixes the name, but possibly not the folder.

## Spike Plan

Work on a throwaway branch.

1. **Flip the switches.** Add `useEsModules()` and set the target to `es2015`. Add `kotlin.js.ir.output.granularity=per-file` to `gradle.properties`.
2. **Confirm the build still sails.** Run `:web:jsBrowserDevelopmentWebpack` and a production build. Watch for the reefs listed below. Record bundle size and build time against the current numbers (web.js: 24MB dev, 1.9MB prod).
3. **Lazy-load one trivial function**, Seskar first and hand-rolled if needed. Pass a real main-bundle object in, such as `Portal` or a `Tap`, and do an `is` check on the far side to prove the runtime is shared.
4. **Inspect the output.** Check for a second chunk file in `web/build/kotlin-webpack/js/...`, and in the hand-rolled course, read the real path to use in `import()`.
5. **Test in the browser**, in both dev and **production**. Check the network tab to see the chunk fetched only when the route is visited. Production is where dead-code elimination could strip code reached only by a string.
6. **Check the passwordReset standalone** still builds and runs, along with the `config.d` multi-entry fragment.
7. **Try two lazy routes sharing a class.** Confirm the class isn't duplicated into each chunk in a way that splits identity.
8. **Lifecycle:** confirm a lazy route's coroutines cancel when the route is disposed. This should be automatic with one runtime.

## Reefs to Sound

- **DCE in production.** Code reached only through a `js("import(...)")` string could be judged unused and stripped. `@JsExport` should anchor it, but this is unproven.
- **Chunk path resolution** in the hand-rolled course. See course B above.
- **Shared-class duplication.** One user reported that a class used by two `@Lazy` functions in different files was copied into each chunk. If so, identity could split between chunks. Check this against webpack's `splitChunks`.
- **Per-file build issues.**
  - [KT-71217](https://youtrack.jetbrains.com/issue/KT-71217): a "Can't resolve void.mjs" failure with kotlin-wrappers, fixed in 2.2.0. Its root cause was a missing `main` call or `@JsExport`.
  - Related case-sensitivity warnings on Windows.
  - An old report of `useEsModules()` breaking `jsBrowserDevelopmentWebpack`.
- **Dev-loop cost.** Webpack processes many more modules under per-file, so dev builds may slow even as tree-shaking improves.
- **`es2015` target** drops very old browsers.
- **`publicPath`.** If webpack's `auto` guess misses, set `output.publicPath = "/js/streetlight/"` in `config.d` so chunks load from the served path.

## Resolved Since We Last Looked

- [KT-70652](https://youtrack.jetbrains.com/issue/KT-70652/Kotlin-JS-JsExport-doesnt-work-with-granularity-per-file): `@JsExport` produced no export block under per-file. Fixed in 2.2.0.
- [KT-71365](https://youtrack.jetbrains.com/issue/KT-71365): file-level exports went to the root module, which blocked lazy modules. Fixed in 2.2.0.

## Fallback: Standalone Bundles with a Narrow Seam

If per-file founders, separate bundles can still work with care:

- **Lifetime:** pass an `AbortSignal`. The route bundle builds its own `SupervisorJob` scope and cancels it on `abort`.
- **Calling into the main bundle:** pass the main instances, such as `Portal`, and reach them only through an `external interface` with `@JsName`-pinned, non-`suspend` members. Return a `Promise` or take a callback for results. Coroutines launched this way follow the main bundle's lifetimes.
- **Never** `unsafeCast` to Kotlin classes or scopes across bundles. Production member names differ between bundles, `is` checks fail, and `Job` keys don't match.

## References

- [Seskar README](https://github.com/turansky/seskar): `@Lazy`, setup, and requirements
- [kotlin-wrappers webpack lazy modules example](https://github.com/JetBrains/kotlin-wrappers/tree/master/examples/react-lazy-modules-webpack)
- [kfc-plugins](https://github.com/turansky/kfc-plugins): per-file described as required for lazy modules (now Vite-based)
- [Kotlin/JS project setup: output granularity](https://kotlinlang.org/docs/js-project-setup.html)
- [`@JsFileName` API](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.js/-js-file-name/index.html)
- [KT-70652](https://youtrack.jetbrains.com/issue/KT-70652/Kotlin-JS-JsExport-doesnt-work-with-granularity-per-file), [KT-71365](https://youtrack.jetbrains.com/issue/KT-71365), [KT-71217](https://youtrack.jetbrains.com/issue/KT-71217)
- [kjs-chunks](https://github.com/cybernetics/kjs-chunks): an older proof of concept, fragile, for history only
- [Habr discussion of Seskar and the duplication report](https://habr.com/en/users/andrew_k_21_12/comments)

## Progress

### Decisions

- Per-file granularity is set in `web/gradle.properties`, so only `web` changes. KGP reads the property per project.
- Seskar 4.66.0's compiler plugin is built against Kotlin 2.4.20, so Kotlin needs no bump.
- The loader is independent of `RouteInflator`. `lazyRoute(loader)` in `streetlight.web.view` launches an effect, awaits the chunk, and rebuilds the content in a new `RouteScope`.

### Steps

1. Switches flipped: `useEsModules()`, `es2015`, per-file in `web`. The dev build sails once `10-standalone.js` points at `streetlight-web-<name>.mjs`, which stays in the same folder. Dev `web.js` grew from 27.1MB to 36MB, and passwordReset shrank from 21.0MB to 19.1MB.
2. Seskar `@Lazy` on `lazySandbox`. The compiler plugin emits `lazySandbox__lazy__module.mjs`, but `jsDevelopmentGenerateLazyModules` fails with `NoSuchMethodError: SequencesKt.sequenceOf(Object)`. The Seskar Gradle plugin is built with Gradle 9.7.1 and calls a stdlib overload that Gradle 8.13's embedded Kotlin lacks.

3. Gradle bumped to 9.5.1, the last release AGP 8.x supports. Gradle 9.6 removed an internal API that AGP 8.12 uses, so 9.8.1 fails to configure `:app`. AGP 9 needs `:app` split from the KMP module and `pondui` moved to the KMP Android library plugin, which is left for its own bounty. Seskar's lazy-module task runs on 9.5.1.
4. The sandbox chunk splits. Dev emits a 54KB `lazySandbox__original__module` chunk and prod a 4.6KB `356.js`. `viewSandbox` is absent from `web.js`.
5. Production sizes compared with HEAD, built from a `git archive` copy: `web.js` 3.91MB to 3.10MB, `passwordReset.js` 992KB to 327KB.
6. Chunks load from the bundle's build-id path, which `serveBundle` serves as a directory, so the immutable cache policy holds for them.

7. A lone onboard split cost the main bundle 36KB beyond its 13.5KB chunk, since each main bundle module a chunk imports keeps its exports and drops out of webpack's module concatenation. Export definitions in `web.js` rose from 429 to 586.
8. Routes grouped by `AppSection`: `Core` in the main bundle, `Studio` in its own chunk through `lazyStudio` and `viewStudioPortal`. Production `web.js` went from 3.10MB to 3.05MB, with a 98KB Studio chunk.

### Open Questions

- Browser check in dev and production: the chunk fetched only on the sandbox route, and the subrouter working inside it.
- Spike steps 7 and 8, shared classes across two lazy routes and lifecycle, are not yet tried.
- `jsBrowserTest` and the Playwright `jvmTest` are not yet run under the new output.
