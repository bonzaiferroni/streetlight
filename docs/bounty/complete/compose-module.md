# Compose Module

Create `compose`, the new Compose Multiplatform flagship app, as a hello world on desktop. `app` and `pondui` stay in the hold untouched.

## Shape

| Part | Decision |
|---|---|
| Module | `:compose` at `compose/`, package `streetlight.compose` |
| Plugins | `kotlinMultiplatform`, `composeMultiplatform`, `composeCompiler` |
| Targets | `jvm()` only. Android comes later in its own module. iOS uses SwiftUI over `model`, so `compose` never targets it |
| UI | Foundation only, no Material |
| Dependencies | Direct coordinates from the catalog, since the `compose.*` aliases are deprecated as of 1.10 |
| Entry | `jvmMain` holds `main()`, `commonMain` holds `App()` |

## Steps

1. Catalog: bump `compose-multiplatform` to 1.12.2, add runtime, foundation and ui coordinates.
2. `model`: replace the `compose.runtime` alias with the catalog entry.
3. Create `compose` with its build, `App()` and `main()`. Include it in `settings.gradle.kts`.
4. Compile `model` and `compose`, then the dependents of `model` (`server`, `web`).
5. Docs: `docs/packages/compose.md`.
6. Run on desktop.

## Decisions

- Compose Multiplatform 1.12.2 is the latest stable (1.13.0 is in beta). Kotlin stays at 2.4.20; 2.4.21 is out but nothing here needs it.
- `compose.desktop.currentOs` pulls in Material 2 through `desktop-jvm`. Excluding `org.jetbrains.compose.material` leaves the app compiling and running.
- `kotlinx-coroutines-swing` added for `Dispatchers.Main` on desktop.
- Hot reload is bundled with the Compose plugin as `hotRunJvm`; no configuration needed.

## Progress

- [x] Step 1
- [x] Step 2
- [x] Step 3
- [x] Step 4: `model`, `compose`, `server`, `web` (js, jvm) compile
- [x] Step 5
- [x] Step 6: `:compose:run` opens the window, no exceptions in the log

## Open Questions

1. iOS: `model` and the modules beneath it (`kampfire`, `kabinet`, `koala`) have no Apple targets. Adding `iosArm64` and `iosSimulatorArm64` plus an XCFramework is model-side work, and Linux can cross-compile klibs but cannot link a framework. Recommend a bounty of its own, so `koala`'s fitness for native is weighed on its own terms.
