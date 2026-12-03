# Module tools.svg.guilloche

## Introduction

Guilloche fields: wide fields of fine wavy lines that follow a grid and warp across it. `guilloche.py` writes each field to `www/svg/guilloche-<name>.svg`, run as `python3 guilloche.py [names...]`; no names writes every field.

## Fields

A field is a function in `FIELDS` that returns the file's text. It draws its strands with `strand`, which samples a curve and joins the samples with smooth cubics.

| Rule | Detail |
|---|---|
| Color | Black strokes only. A field is used as a mask, and the stylesheet that shows it gives it its color |
| Edges | None. The field runs past its viewBox, and the element that shows it fades it out |
| Stroke | `vector-effect="non-scaling-stroke"` at width 1, so the line stays fine at any size |
| Size | Path data in relative whole units; a field stays under about 50 KB |

A field is checked by rendering it with `rsvg-convert`, its stroke swapped for a light color over a dark background.
