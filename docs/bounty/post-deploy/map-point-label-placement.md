# Map Point Label Placement

On Streetlight's map, the labels of nearby points overlap each other. The map of the realm in bonvoya avoids this by giving each label the first free side of its icon, which MapLibre does for symbol layers through `text-variable-anchor`.

Our points are HTML elements, a `maplibregl.Marker` each in `PointMarkerElement`, and MapLibre does not check those against each other.

## Approach

Do the same for our own elements, once the map settles:

1. Take the attached markers in order of importance, the one in focus first.
2. Try each side of the marker, below, above, left, then right, against the bodies of the markers and the labels already placed.
3. Set a class for the first side that fits, and hide the label when none does.

The label keeps its sublabel, ellipsis and shadow, which are CSS.

The alternative is to move the labels to a symbol layer. MapLibre would place them, but the CSS would be lost, and each point would need an unseen icon of the marker's size to keep labels off it. It suits a map of thousands of points.

## Questions

- What makes a point important: its light, its type, or its distance from the center?
- Should a label hold its side while the map pans, so that it does not flicker?

## Related

- `koala/src/jsMain/kotlin/koala/model/PointMarkerElement.kt`
- `koala/src/commonMain/kotlin/koala/model/MarkerStyle.kt`
- `koala/src/commonMain/kotlin/koala/model/configureMarker.kt`
- `tools/bonvoya/page/realmMap.js`, for the symbol layer
