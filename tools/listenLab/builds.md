# Listen Builds

A build is a version of the studio's listen analysis, numbered from 0. Its exports of the reference captures ("Export Analysis") are kept in `data/listen/output/v<build>/`, named for the song, and `builds.py` scores them against the reference sets. Each build's entry records its scores, its analysis time once exports carry it, and the navigator's observations from using it.

## v0 (2026-12-07)

The first numbered build: the audio check and start, every section bound kept, letters by alignment, and section names by place.

Scores (`builds.py`), on the captures:

| Song | Start | Tempo | Sections | Bounds, ½ bar / 1½ bars | Names |
|---|---|---|---|---|---|
| New Slang | +0.00 s | 130.0 | 12 of 10 | 0.20 / 0.60 | 0.83 |
| Bruises | −2.99 s | 139.0 | 12 of 11 | 0.19 / 0.57 | 0.49 |
| Pardon Me | −0.62 s | 107.7 | 13 of 9 | 0.50 / 0.60 | 0.39 |
| Mean | | | | 0.30 / 0.59 | 0.57 |

The tempo of a song whose sections are marked by ear is the lab tracker's own reading of the official audio, so it cannot catch a tempo the tracker gets wrong; Bruises is one to confirm.

Observations:

- New Slang: a silent intro section comes before the real one, and a silent outro after the real one. The silent sections are not notation to capture and could be dropped.
- Bruises: the same doubled intro and outro as New Slang.
- Bruises: the timing seems wrong, as it did in the build before.
- The section analysis is a step up. Beyond the ghost intro and outro, some sections bleed into their neighbors.
- The section buttons under the review's playback cut their labels off with no ellipsis.
- Review playback has no way to stop.
- A capo should be carried into the analysis, as the expected tracks are, so the report can adjust: `ExpectedTracks` renamed `ListenParams` with the new property.
