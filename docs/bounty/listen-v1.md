# Listen V1

The next build of the listen analysis, `LISTEN_BUILD = 1`, to start in a new session. Build v0 and its scores and observations are in `tools/listenLab/builds.md`; the lab's findings are in `docs/bounty/music-analysis-lab.md`; the lab's tools, data and practices are in `tools/listenLab/README.md`.

## Where v0 Left Off

Shipped in v0: the audio check and music start (`musicStart.kt`, `listenAnalysisOutcomeOf` gives `ListenProblem.noMusic`), every section bound kept, groups by alignment with underlap, roles by place (`sectionRoles.kt`), import of audio files, the build id and analysis time on every analysis. Fixed after the v0 exports but before V1 work: the section block ellipsis, a stop orb in the section detail, the build id. Not yet compiled by the agent; the navigator compiles.

**A test waits on V1** (found 2026-12-17): `ListenAnalysisTest`, "a passage that returns after another is heard in its first group again on the bar lines", plays 12 bars of one progression, 12 of another, then the first again, and expects the groups `[0, 1, 0]`. The analysis gives `[0, 1, 2, 3]`: four sections, and the passage that returns is not matched to its first. The test is from 2026-12-05, before v0 kept every section bound, so decide whether the test or the grouping is right.

Exports of each build go in `data/listen/output/v<build>/`, named for the song; `builds.py` scores them, and each build gets an entry in `builds.md`.

## Targets

1. **`ListenParams.capo`.** Rename `ExpectedTracks` to `ListenParams` with a `capo`, carried into the analysis as the tracks are. A capo dropdown, none to 7, in the "Listen for" row (wizard and editor). The report shows the key and chords as the shapes played, as "D major, capo 1" where Eb sounds. `Music` has a `capo` field (navigator, 2026-12-07): the notation is written as played, with its capo set, and sounds `capo` higher. Pardon Me (capo 1) is the song that wants it: the analysis hears Eb major, which reads D major, capo 1, as the chart has it.
2. **Ghost sections.** New Slang and Bruises open on a near-silent Intro before the real one and close on a near-silent Outro after the real one. Ideas: find where the music ends as the start finds where it begins, and trim it; or drop a section whose level stands far below the song's. Work it in the lab first, scored with `builds.py` and the references.
3. **Bruises' timing.** The navigator hears it wrong, as in the build before. The lab's truth tempo for Bruises is the lab tracker's own reading (139 bpm), so it cannot catch the fault: check by ear notes, half or double time, meter and downbeat phase. Before diving in, survey the research and techniques for tempo, beat and downbeat tracking (the navigator asked for this), and note what may help.
4. **Instrument separation.** The navigator and Rustbeard's writeup is `docs/bounty/instrument-separation.md`: deep separation (HTDemucs, RoFormer, Open-Unmix), transcription (MT3, Basic Pitch), and classical DSP (HPSS, NMF, multi-pitch streaming). The aim is to tell which notes go in each track. Read it, look up research of our own, try it in the lab, and record cost against the 30 s budget (Cost in the findings doc).

## Also Open

- Section bleed into neighbors (navigator, v0). New Slang's second chorus splits at a stray bound and matches nothing under underlap; joining bounds whose two sides align with one earlier section would heal it.
- Pitch reads in `musicStart.kt` downsample by block averaging, where the lab used a filtered resample; confirm on a real capture.
- A stereo import is analyzed from its first channel; a downmix may be wanted.

## Lab Results (2026-12-07)

Findings and numbers are in `docs/bounty/music-analysis-lab.md` (Tempo and Meter V1, Ghost Sections, Separation, Cost, and items 12–16 of For Music Studio).

- **Capo**: pure transposition; no lab work wanted.
- **Ghost sections**: two faults. The edge-run rule names two neighbors Intro (or Outro) and each stays a section: join runs of one edge name. The room after the last note is a section: end the analysis at the music's end, found as the start is, run backward.
- **Bruises' timing**: the triple comb read the true bar (185 bpm, 4/4) as three beats of 139. A candidate whose own beat lag does not repeat now scores nothing, at no cost on GuitarSet. At the half tempo (93) the lab's beats still sit on the backbeat; Beat This fixes that at 2.7–8 s a song.
- **Separation**: HTDemucs is past the budget (221 s a song on one thread). Spleeter's vocal model as ONNX (3.8 s) carries most of the gain: unsung sections named Instrumental (SALAMI names 0.43 → 0.53), vocal entries as bounds, and the melody read from the stem (note F 0.52 → 0.70 at equal level). Its drum model frees the snare from the strums. Basic Pitch and HTDemucs are ruled out.

## Kotlin Plan

In order, for the morning:

1. Tempo gate in `tempoGuesses.kt`: drop a candidate whose beat lag's onset autocorrelation is not above zero.
2. The music's end beside `musicStart.kt`, and the sections and beat grid cut there.
3. Runs of one edge role joined in `sectionRoles.kt` or where sections are built.
4. `ListenParams` with `capo`, `Music.capo`, and the notation written as played.
5. Spleeter's vocal model through ONNX Runtime (Java): frame vocal shares, unsung sections as Instrumental, voice steps in the bound curve, and the melody read from the masked stem. The model is `csukuangfj/sherpa-onnx-spleeter-2stems` `vocals.onnx` (39 MB, Apache 2.0); how the studio ships or fetches it is the navigator's call.

## Questions

1. **Bruises' tempo octave**: 185 or 93? Both are the same grid; the prior picks 93 on the capture.
2. **Beat This**: worth bringing in (a second model, 77 MB at full size, small model lighter), or the user's downbeat marker alone for now?
3. **The model files**: bundled with the app, or downloaded on first use of the listen feature?
4. **Capo and the voice track**: written as played means the sung melody is written a capo lower than it sounds, as a transposing part. Fine, or should the voice stay at pitch?
