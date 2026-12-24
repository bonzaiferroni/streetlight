# Bundled Icons

Bundle the site's icons with the app and draw them from local resources, mapped from the `Svg` URLs the shared code already uses.

## Shape

| Part | Decision |
|---|---|
| Source | `www/icon`, the files the web serves, synced into the app's resources at build time |
| Sync | A `Sync` task assembling `src/commonMain/composeResources` and `www/icon` (as `files/icon`) into a build directory, set as `commonMain`'s resource directory with `compose.resources.customDirectory` |
| Mapping | An `Svg` at `/www/icon/foo.svg` is the resource `files/icon/foo.svg` |
| Painter | `rememberSvgPainter(svg)`: reads the bytes once per icon with `Res.readBytes`, decodes them with `decodeToSvgPainter`, and is empty while it loads |
| `Icon` | Draws an `Svg` tinted with a color read in the draw phase, as the web's mask; the cousin of koala's `icon` |
| Animation | Out of scope; the animated variant draws its first frame until the flair badge's renderer |

## Steps

1. Sync task and custom resource directory.
2. `rememberSvgPainter` and `Icon`.
3. Compile compose.
4. Docs.

## Decisions

- `syncComposeResources` copies `src/commonMain/composeResources` and `www/icon` into `build/generated/appComposeResources`; `customDirectory` takes it through `layout.dir(…)`, which carries the task dependency, so the resource tasks run after it. The fonts' `Res` accessors are generated as before.
- All 2629 icon files are bundled, about 2.3 MB of SVG.
- Icon bytes are kept in a map for the app's life; each `rememberSvgPainter` decodes its own painter for its density.
- `Icon` takes its color as a lambda read in `drawBehind`, and defaults to three units, the 24-unit view box at the wide rem.
- An `Svg` outside `/www/icon/` is an error; only the icons are bundled.

## Progress

- [x] Steps 1–3: compose compiles, 2629 icons synced
- [x] Step 4: `compose.md`

## Open Questions
