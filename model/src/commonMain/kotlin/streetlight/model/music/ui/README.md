# Package streetlight.model.music.ui

## Introduction

The presentation model of notation: the domain model of `streetlight.model.music` translated into a structure a UI can consume, on web or compose. Each toolkit renders from it and supplies no layout of its own.

## Dependencies

| Package | Provides |
|---|---|
| `streetlight.model.music` | The songs and tracks it lays out as notation |

## Music Source

A `MusicSource` is a snapshot of the sheet focused on a `MusicTarget`: a track, a section and a notation, each the whole music when absent. It unfolds the target into a measure grid and a `TrackSource` for each track it holds. Tick 0 is the target's first downbeat, measure 0 is the pickup before it, and every other measure is a full measure of the time signature, so a measure's tick and length follow from its index.

A target holding a notation and a section is accompanied: each other track's notation for that section joins on the target's grid, its pickup the target's own and its events cut to the target's span. The source holds the accompaniment whether or not a view shows it; a reader of the target's own notes takes `targetTrack`, never a track by its place in the list. `targetOf` builds a notation's target, with its track and the first section it plays in.

A track's events are sorted by tick, and those of a poly track overlap, with no event for a rest. Each carries the `notationId` and index of the note it comes from, so an edit traces back to its notation. A melody track carries the syllables of its lyric track among its events.

A track's measures and lines are spans of indices: a measure over the track's events, and a line over the measures, broken by each notation's `measuresPerLine`.

A track's spans list each time it plays a notation or an arrangement, each arrangement ahead of what it holds. The spans that are not arrangements are the notations that compose the track, back to back; an arrangement's span marks where a clip or target bound to it plays.

## Mix Timeline

A `MixTimeline` lays a mix's session out in ticks from its start, read from the source of the whole song: the lead-in, each capture in the order of the mix's items, then the performance of the whole song. Every capture and the performance start on a downbeat of the session's measure grid, after what came before has ended and with room for their pickup. A capture lists the downbeats where its audio plays again: each time its track plays the notation in the performance, and, while it keeps time, each whole loop of it end to end from its own end until the performance's pickup. The click stops at the end of the first capture that keeps time.

## Drawing

A view draws a `MeasureLine` of a track and derives what it draws from the events: a note's onset across its measure, its heads and ledgers from the track's `StaffWindow`, and its value from its beats. An event's `held` is the time it sounds, a note's under its notation's articulation, read by playback and pitch rolls and never by notation. An event's `sungMidi` is the key a voice sings to follow it: a note's pitch, or a chord's root. Notation draws a note's own `articulation` instead, as the slurs `slursOf` finds. A drum draws as its heads alone, and a rest draws nothing.

## Tests Wanted

- a mix's first capture starts on the downbeat after the lead-in, its pickup within the lead-in
- a capture with a pickup starts on the first downbeat that leaves room for its pickup after the capture before it
- a capture plays again at each time its track plays the notation in the performance
- an item whose notation the song no longer holds is left out of the timeline
