# Bounty: Music Analyzer

The study focus records a take over a lead-in and click, and `MusicAnalyzer` reads its pitch by YIN and its attacks
by spectral flux. `notationFeedbackOf` aligns them to the notation by banded DTW into `NotationFeedback`, summarized as
text under the notation. A test take of the study's own synth tones scored 27 of 27 notes, 1 cent, 37 ms behind ± 20 ms,
so the foundation holds. What follows is what was discussed and not yet laid.

## Bounty

- `web`
  - **StudySession.kt**:
    - Remove the `td:` test tones in `capture()` once the analyzer is trusted
    - Decide whether a study follows the flow of its sheet or stays a snapshot; `StudyHost` is the likely home once the
      study gains a writer
  - **MusicAnalyzer.kt**:
    - Correct the ~35 ms onset bias: a frame is stamped at its center and only reads voiced once the tone fills it;
      stamp an onset at the start of the frame where the flux rises, then re-run the synth test toward 0 ms
    - Tune `MIN_CONFIDENCE` and `MIN_RMS` against a real voice and mic
    - Hold the capture's `startClock` as it arrives, so frames can be placed on the clock during the take
  - **NotationFeedback.kt**:
    - Widen `BAND_SECONDS` to 2 s: a sung take read 993 ms ahead ± 30 ms, pinned against the 1 s band, so the true
      offset may be larger
    - A note tied across a barline appears in two measures and is counted twice; key the counts by source
    - Chord notes give `null`, the same as a missed note; separate the two before chord tracks are scored
  - **studyFocus.kt**:
    - The summary counts tied notes twice (see above)
    - Report the systematic offset (median) apart from the per-note spread as its own figure
  - **MusicPlan.kt**:
    - Factories want attention: a private constructor with a `musicPlanOf(layers, waveStarts, secondsPerTick)` that
      returns `null` for nothing to sound, so playback builds through it rather than `copy`, and the `require` moves
      to the factory. `firstTick` stays derived; a constructor property would go stale through `copy`
- Documentation: model README rows for `MusicAnalyzer`, `NotationFeedback` and `StudySession`

## Next

- Live feedback: online DTW (Dixon's OLTW) following the take frame by frame, filling `NotationFeedback` live; the
  post pass stays the solid result
- `FeedbackLayout`: an overlay of the notes as sung, placed by tick from `NoteFeedback.time`, `ticks` and `pitch`
- The uncalibrated timing message, once its place is decided; until then an uncalibrated take scores late by the
  setup's latency
- Chord tracks: a chroma or pitch-class profile against the expected chord, not YIN
- Tests once the shape is stable: YIN on a synthesized sine of known pitch, DTW on a known offset

## On Hold

- Clip association: in-memory takes are saved to the database only when the sailor chooses; a clip bound to a whole
  track, or to an arrangement nested in the one played, is ignored by the notation plan
- A setting for guide notes repeated through playback
- A configurable drummer
