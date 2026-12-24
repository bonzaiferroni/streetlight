# Promo Pipeline

Long bounty. Each promo shot owns its content and data, rendered without a server or database, and is captured by a
script in `data/promo`.

## Shape

- `web/src/jsPromo`: a `promo` compilation of web's js target, associated with `main` and `test`. Its `main()` reads
  `?shot=` and mounts that shot's view against `buildTestApp` and the `Test*Client` fakes.
- One Kotlin file per shot holds its view and its fake data.
- `data/promo/promo.mjs` serves the promo bundle over HTTP and drives capture; `data/promo/<shot>.mjs` scripts the
  shot.

## Steps

1. 🍻 Split `render.mjs` into `promo.mjs` and `fizzbuzz.mjs` (old script in `data/promo/archive`).
2. 🍻 Gradle: the `promo` compilation, bundled by esbuild rather than webpack.
3. 🍻 Promo entry point and page: mount by shot, with the site stylesheet and assets.
4. 🍻 Theme shot content: logo and `themeForm`.
5. 🍻 `promo.mjs`: static server over the promo bundle and `www`; camera by CDP clip and scale.
6. 🍻 `theme.mjs`: zoom on Background (3s), out while dragging lights (6s), in on Glow Settings (3s), out while changing
   values (6s), back into Background for the loop. 540×480.
7. 🍻 Documentation.

## Decisions

- Theme viewport is 1080×960 CSS px, so the form lays out in two columns and the zoomed-out frame shows the whole page.
- The loop is 18s, so the shot paces the color flux (30s) and the flame glow (10s) to 18s and 9s.
- Lights circle and sliders run out and back, so every value ends where it began.
- Fizzbuzz stays on the dev server's data for now.
- Promo content stays out of main source sets; main changes only to make promos possible.

## Progress

- `associateWith(test)` works: the promo compilation sees `buildTestApp` and the fakes.
- Web's webpack is left alone; esbuild bundles the promo output in about a second.
- The camera is a CDP `Page.captureScreenshot` clip with `scale`, at device scale 1. Close shots rasterize sharp.
- `out/theme-fast-1.webm` captured; the loop seam matches.

## Questions

1. 🍻 Stylesheet: `KtStyles` and `buildSiteStyles()` moved from `ServerResource` to `web/.../page/siteStyles.kt`; the promo adds it at startup.
