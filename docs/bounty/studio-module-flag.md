# Studio Module Flag

`loadStudioModule` (`web/.../web/model/studioModule.kt`) guards against loading `studioModule` twice with a file-level `isStudioModuleLoaded`. The flag outlives the Koin it describes.

## Issue

- A test, or any code, that builds a fresh Koin after the studio portal has run finds the flag already set, so `studioModule` never loads into the new Koin. The first `app.get<TrackPlayer>()` then fails with a missing definition, far from the cause.
- Loading twice without the guard would replace the definitions and build a second `StudioAudio`, splitting recording and playback across two audio clocks.

## Fix

Tie the loaded state to the Koin instance rather than the file, such as by asking Koin whether it holds a `StudioAudio` definition without creating one, or by keeping the set of loaded section modules on `AppContainer`. The same shape then serves any later section module.

## When

Before the first test that builds more than one Koin in a run, or before a second section module lands.
