# Bundle Sections

What belongs in the main bundle, and how each section of the app keeps its own code out of it. From the measurement of 2026-12-26. The navigator wants a grand look at the whole, once there is more of the problem to see. It is not out of hand today.

`bundle-chunks.md` holds how the chunks came about. Sizes over time are in `logs/bundle`, which is not in git.

## Sizes

After gzip:

| Bundle | 2026-11-08 | 2026-12-26 |
|---|---|---|
| Main, `web.js` | 629 KB | 739 KB |
| Dash | 86 KB | 67 KB |
| Studio | 75 KB | 198 KB |
| `locationApp.js` | 395 KB | 401 KB |

The source map credits nearly half of Main to no file, so the two leaks below do not explain all of its growth.

## Leaks

A chunk splits by file. One reference from Main to anything in a file can bring the file with it, and what that file needs in turn.

1. **Dash, through the guest's welcome.** `wireSignInDialog.kt` calls `getAccountEditor`, which lives in `dashFactories.kt` with the factories of the scouts and editors. `LocationScout`, `EventScout`, `GalaxyEditor` and `MediaEditor` are in Main since `4a7de91ed`, 2026-12-22. `web model` in Main went from 36 to 90 KB before gzip.
2. **Studio, through `ApiClient`.** It creates a `MusicClient`, whose calls carry `MusicShareContent`: a `Song`, a `Music` and every `Track`. Their serializers bring the music model, about 46 KB before gzip. Only `MusicShare`, in the Studio, calls it. Found by reading the code and the source map, not yet proven by a build without it. The rest of Main uses the ids, and `Request` uses `Song`.

## Ideas

- **A client for each section**, from the navigator: `StudioApiClient`, given to the Studio's models as `studioApi` and registered in `studioModule`. It would hold `MusicClient`, and whatever the Studio calls next. Dash could have one as well.
- **A client as an extension of `ApiClient`**: `val ApiClient.music`, in `MusicClient.kt`. Calls still read `api.music`, but nothing marks the client as the Studio's, and the server's `DaoFacade` mirror is less plain.
- **`getAccountEditor` in a file of its own**, `accountFactories.kt`. `AccountEditor` itself stays in Main while the guest's welcome uses it.
- **A warning from `measure.py`** when a Dash or Studio file is in Main. The navigator is for it, 2026-12-26. The first leak went unseen until a measurement was taken.
- `lazy` inside `ApiClient` does not help: it puts off creating the client, but the code still ships in Main.

## Questions

1. Which clients does Main itself call? The others are candidates for a section's client.
2. The guest's welcome uses `AccountEditor` only for its "Delete my posts" checkbox (`sweepPostsCheckBox`). Is a smaller model worth it?
3. What is in the part of Main that is credited to no file?
