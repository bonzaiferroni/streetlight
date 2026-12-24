# Pitch Cursor

A circle on the now line of `studyTrace` at the pitch sung, which the singer steers onto the expected note, as a minigame. It was built and then set aside because it made the live view busy, and the green hits proved enough feedback without it.

## Shape When Built

- `drawPitchCursor` in `pitchRollCanvas.kt` remains, uncalled. It drew the newest trace point on the now line, scaled by `RollScale`, faded with rms on the trail's loudness ramp, green when `SungPitch.isOnPitchOf` the note held at the playhead, and hidden once the point fell an eighth behind the playhead.
- It had its own canvas over the roll, redrawn from the playhead, recording state, trace and traced clip. Over the bars read fine: it moves fast enough that covering them did not matter.
- The radius matched the hints, 8px, so on pitch it lands on a hint as it comes due.

## Findings

- Raw frames made the cursor erratic, even on a held note. The trace grows steadily, about 1.6 points per animation frame at a 10ms hop, so the jitter is in the pitch, not in delivery.
- A median of 5 voiced frames did little on its own.
- An exponential smoothing after it, with a 120ms time constant, made the cursor far easier to follow and settled vibrato on its center.
- The smoothing was applied in `pitchTraceOf`, which the hits also read. Greens became harder to get, likely because the lag at each change of note ate the hit window of short notes. Both filters were removed.
- A swing from the top of the roll on the first "merrily" of Row Your Boat logged as a fresh run at 78.5 against an expected 74 at full voice. It may be the voice itself; unresolved.

## Bounty

- `web`
  - **StudySession.kt**:
    - Smooth a copy of the trace for the cursor alone, so hits keep reading the raw trace
    - Strip the `td:` trace logs in `capture`
  - **studyFocus.kt**:
    - Restore the cursor canvas over the roll and its effect
    - Gate the cursor behind a setting, as a minigame mode
  - **pitchRollCanvas.kt**:
    - Draw the cursor from the smoothed trace

## Questions

1. A One Euro filter loosens on fast moves, which would keep note changes crisp, but it may let vibrato back through. Worth a trial against the fixed time constant?
2. Should the cursor snap toward the expected note within a range, biased but never exact, so vibrato does not read as off pitch?
