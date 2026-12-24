# Flair Badge

Add the flair badge to the `Minimal` feed row, drawn by a renderer of the icons' SMIL animations. Also: the row's title loses its bold, to see how it looks.

## Survey

The 600 `-animated.svg` icons use a small subset of SVG and SMIL:

| Feature | Count |
|---|---|
| `animateTransform` (rotate, scale, translate), on `g` mostly | 758 |
| `animate` of `d`, always between paths of the same commands | 206 |
| `animate` of `opacity` | 121 |
| `animate` of `stroke-dashoffset`, `stroke-width`, `stroke-dasharray`, `x2`, `fill-opacity` | 62 |
| `animateMotion` along a `path`, 5 with `keyPoints` | 15 |
| Timing | `values` with `keyTimes` and spline `keySplines`, or `from`/`to`; always `repeatCount="indefinite"`; 5 negative `begin`s |
| Elements | `svg`, `g`, `path`, `circle`, `line`, `rect`, `clipPath` (11 icons), `mask` (4), `defs` |
| Static `transform` on `g` | `translate` 346, `rotate` 5, `matrix` 5 |
| `pathLength` with dashes | 39 |

## Shape

| Part | Decision |
|---|---|
| Package | `streetlight.compose.svg`, the renderer: an XML reader, a document model, timing, and drawing |
| Reading | A small XML reader in `commonMain`; the icons are regular and need no general parser |
| Model | `SvgDocument` of `SvgNode`s, each with its attributes and its animations. A static shape's `Path` is built once |
| Timing | One clock per icon in seconds, read in the draw phase so a frame redraws without recomposing |
| Values | An animated value interpolates the numbers of two keyframes in place, so `d`, transform lists and dash arrays share one interpolation |
| Drawing | Every shape in the one tint color, as the web's mask uses the icon's alpha alone |
| `AnimatedIcon` | Draws an `Svg` with the renderer, beside `Icon` |
| Flair | `Entity.toFlair()` and `FlairIcon` as web's; the badge is the pack's `animated` variant in the entity's color at `--opacity-low`, as tall as the thumbnail |

## Steps

1. Title weight.
2. XML reader and document model.
3. Timing and value interpolation.
4. Drawing.
5. `AnimatedIcon`.
6. `toFlair`, `FlairIcon`, and the badge in `FeedRow`.
7. Compile compose.
8. Docs.

## Decisions

- The title is `regular` at its own weight, no longer semi-bold.
- The badge is the flair pack's `animated` variant in `colorOf(entity.toThemeColor())`, so event badges take `accentFg` with the details. Its opacity is a `graphicsLayer` alpha of 0.25, so overlapping strokes composite as one, as the web's element opacity does.
- The renderer reads XML with its own small reader in `commonMain`, so it carries to Android and iOS without a platform parser.
- An `animateTransform` replaces the element's written `transform`, and an `animateMotion` applies outside it, as SMIL specifies.
- Path data morphs by interpolating the numbers of two keyframes in place; every `d` animation in the set keeps its commands. Values whose numbers do not pair switch halfway.
- A static shape's `Path` is built once per document; a shape whose geometry animates is built each frame.
- Each `AnimatedIcon` runs its own frame clock, read only in `drawBehind`. Documents are read once per file and kept.
- Not covered: `mask` (4 icons draw unmasked), compositing of group opacity (it multiplies into shapes), transforms on a clip path's children, and the web's reduced-motion fallback to the `large` variant.
- `DrawSvgTest` in compose's `jvmTest` draws every animated icon at five times, the one test of the work: the renderer is a parser, and whether the whole set draws is a real uncertainty.

## Progress

- [x] Steps 1–7: compose and its test compile
- [x] Step 8: `compose.md`

## Open Questions

1. `DrawSvgTest` is written and compiled, not run. `./gradlew :compose:jvmTest` runs it.
