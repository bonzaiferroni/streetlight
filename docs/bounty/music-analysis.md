# Music Analysis

Listen to a clip of a music, recorded from played audio or the user's own performance, and propose its key, tempo and time signature, then later its notes. A clip is a reference for analysis, not for playback.

## Principle

Each analysis proposes a theory with a certainty, and the user tests it by ear. Analyses output a score over candidates, not a single answer, so evidence accumulates:

- Clips of one music combine by summing log scores per candidate. Shaky takes wash out, agreement compounds.
- User input is a prior over the same candidates ("pretty sure it's G" weights G and its neighbors).
- An ear test that is approved, rejected or nudged feeds back as a prior.
- Settled results become priors for the next stage: key narrows pitch, beat and meter narrow timing.

## Key

Chroma plus key profiles (Krumhansl–Schmuckler).

1. Chromagram: fold spectral energy into 12 pitch classes per frame, sum over the clip. The chord scoring's chroma is the starting point.
2. Correlate the vector against major and minor profiles rotated through 12 tonics: 24 candidates.
3. Certainty: gap between the top correlations, or a softmax over all 24.

Expect 70–80% exact on tonal pop and folk; misses are mostly relative, fifth or parallel keys, so show the top two or three. 20–30 seconds is enough. Modal music reads as the nearest major or minor.

Upgrades if needed: tuning offset estimation before folding, harmonic/percussive separation to drop drums, Temperley or Albrecht–Shanahan profiles.

Ear test: a tonic drone or scale under the clip.

## Tempo

1. Onset strength: spectral flux (summed rising energy per frame), sharper on the percussive part.
2. Tempo: autocorrelation or tempogram of the onset curve, weighted by a prior near 120 bpm.
3. Beats: dynamic-programming beat tracking (Ellis), which follows drift; report the median tempo.

Expect 85–90% on a clear pulse. The common miss is half or double tempo: offer ×2 / ÷2. A melody sung alone is the weakest case.

Ear test: a click over the clip.

## Time Signature

1. Beat-synchronous features: onset strength, bass energy, chroma per beat.
2. Bar length: score 2, 3 and 4 beats by how well features repeat at that lag.
3. Downbeat: the phase where chord changes, bass and accents land; chroma change is the strongest cue.
4. Subdivision: onsets between beats in 2 or 3, separating 6/8 from 3/4 and catching swing.

Expect 70–80% duple vs triple. 4/4 vs 2/4 is not meaningful from audio; fold them. 6/8 vs 3/4 and odd meters are unreliable. Suggest with a confidence, default 4/4, and let the user tap the downbeat, which corrects phase and tempo octave together.

Ear test: a click with an accented downbeat over the clip.

## Notes

Later stage. A pitch tracker (pYIN) feeds a note decoder (HMM / Viterbi) that favors scale tones of the key on the beat grid. Same loop: propose, play back, correct.

## Status

Built: `ListenFocus` in the music editor records free clips (`ClipType.Listen`, bound by `ListenClip`), plays the latest back, and analyzes it for key and tempo, each guess applied to the music. Key uses rms-weighted chroma with harmonics thinned; tempo scores peaks of beat repetition across 1, 2 and 4 beats. Synthetic-audio tests live in `ListenAnalysisTest`.

Observed on a folk recording in C major: G 46% / C 44%, the fifth lean from strong 3rd harmonics. Tempo 107 at 37% against a tapped 109.

## Next Steps

- Gather reference clips with known key and tempo (the navigator's guitar take of At the Bottom first) to calibrate `HARMONIC_SHARE` and both certainty temperatures.
- Count only interior peaks in `tempoGuessesOf`: a range edge is not a peak.
- Windowed tempo for live drift: score 8–10 second windows and combine.

## Sections

The goal is the music's list of named sections with measure counts, in order. An overlay of measures on the waveform is a guide to it, not the product.

- A downbeat marker dragged onto the waveform, with tempo and meter, places a grid of measures.
- A second downbeat marker N measures later fixes the tempo between them exactly and feeds back as a strong prior; each further anchor resets drift.
- Beat tracking lets the grid follow a live player instead of a fixed bpm.
- The user selects runs of measures and names them as sections, whittling the list down.
- Chroma self-similarity across measures suggests boundaries and repeats for the user to accept, rename or nudge.
