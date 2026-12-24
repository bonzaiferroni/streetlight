---
name: chord-scoring-leads
description: Chord chroma scoring calibrated 2026-11-29; open leads for user parameters and noise capture
metadata:
  node_type: memory
  type: project
  originSessionId: e8e45535-1605-41de-844d-bdd4780a655a
  modified: 2026-11-30T01:02:17.720Z
---

Chord studies score by chroma (NotationFeedback.kt, MusicAnalyzer.kt), calibrated on 2026-11-29 to 100% true positive and true negative rates, the negatives tested with the capo one fret off. The settings: MIN_MATCH 0.4, ROOT_SHARE 0.25, QUIET_SHARE 0.2 of loudRms, HIT_SHARE 0.1 shared by live and wrap scoring, chroma 150–4000 Hz smoothed over 150ms.

Open leads the navigator named:
- HIT_SHARE as a user-facing setting, to match their own goals
- A short silence capture (likely during calibration) for noise subtraction, as an edit of its own; the lead-in is not silent (guide tone, click)
- Voicing or chord-family settings, so a D7 can pass for a D
- Strum patterns, eventually; without one, scoring must tolerate natural strumming
- Sung notes still use the fixed MIN_RMS; they could move to the relative gate

**Why:** these were tuned from logged takes; retuning blind would undo it.
**How to apply:** start from these values, and log matches on real takes before changing them.
