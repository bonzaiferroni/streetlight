# Entity Detail

Long bounty: define `EntityDetail` in model and bring the ships in line.

## Shape

- `model` (`streetlight.model.data`) holds `SchemeColor`, `EntityDetail` and the per-entity details, built for a `FeedContext`. `model` already has `Svg`, `SvgFile`, `Url`, the routes and `FeedContext`.
- `EntityDetail`: a non-null `text`, a `label`, an `svg`, a `color`, a `url`, and `isPriority`.
- A detail is shown only when its fact is known, on both ships.
- Web's `ThemeColor` gives way to `SchemeColor`; its CSS value and rgb become lookups on the web side.
- Compose resolves `SchemeColor` with `colorOf`, as now.
- Web's Minimal variant is left for the next bounty.

## Steps

1. `SchemeColor` and `Entity.toSchemeColor()` move to `model`; compose and web consumers follow.
2. Web's `ThemeColor` becomes `SchemeColor` lookups: `cssValue`, `rgb`, `light`.
3. `EntityDetail` and `Entity.toDetails(context)` in `model`.
4. Web: `EntityCell` replaced by `EntityDetail`; `toCells` and the cell helpers retire or build details.
5. Compose: `details` from model, null-text cells gone.
6. Docs.

## Decisions

- `svg` is nullable; a `label` takes the icon's place in the scheme color; with neither, the text stands alone. The web's dim label suffix is gone.
- Count details keep their icon and read "12 locations" in the text, rather than becoming label-only.
- The details are the union of both ships'; web gains details for Media, MediaPost, Star, CustomEntity and EventGroup, and a City's state and a Galaxy's tagline.
- `color` is `null` for a fact of the entity itself, the context's scheme color; `Muted` left the details, and Minimal quiets what goes below the title.
- Compose opens a url that leaves the app (`http…`) on click; a url within the app, such as an event's location, waits for the route property.
- Entity-derived builders live in model and are public where an edit preview uses them: `eventDetails`, `locationDetails`, `costDetail`. The web's one-off cells, `startsAtCell`, `starCell`, `postedAtCell` and `linkCell`, stay in `cellGrid.kt` and return `EntityDetail`.
- The web's `SchemeColor` lookups are `cssValue`, `rgb` and `light` in `SchemeColorCss.kt`; `Ink` and `Muted` were added to them. `MarkerType.themeColor` is now `schemeColor`.

## Progress

All steps done. `model`, `compose` (main and test), `web` (JS and JVM) and `server` compile.
