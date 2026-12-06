# Band Lab

Python experiments behind AutoBand: a band of drums, bass, keys and harmony that follows a live performer. Every band decision is causal: a sound at second t is decided from input frames ready by t − `follow.LATENCY`. Findings and interface notes are in `notes.md`.

## Setup

The lab runs on the listen lab's venv, `../../data/listen/venv/bin/python`. Takes are written to `data/band` (gitignored), or to `BAND_OUT`.

```sh
../../data/listen/venv/bin/python run.py                     # every song, default styles
../../data/listen/venv/bin/python run.py drift --keys=pad --harmony=ooh --bass=walk
../../data/listen/venv/bin/python capture.py <wav at 22050 Hz> <bpm> [beats per bar] [name]
../../data/listen/venv/bin/python beatlab.py                 # beat followers compared
../../data/listen/venv/bin/python chartlab.py                # chord followers compared
```

`capture.py` reads a mono 22050 Hz wav; `ffmpeg -i <in> -ac 1 -ar 22050 <out>.wav` makes one from a studio export.

## Modules

| Module | Holds |
|---|---|
| `tones.py` | Tone instruments for the performer (voice, strummed guitar) and the band, and a room |
| `songs.py` | Test performances with ground truth: chart, melody, a tempo the performer drifts through |
| `ear.py` | Frame features stamped with the second each becomes available: onset flux, peak chroma, bass chroma, predominant pitch |
| `follow.py` | Beat followers: `DpFollower` (the band's) and `PllFollower`, and their score |
| `chart.py` | `ChartFollower`: key, the chord heard per beat, and the chord committed before each beat |
| `band.py` | The conductor (`conduct`) and the members, each a function from the conductor to notes, and rendering |
| `run.py`, `capture.py` | Takes of the test songs and of a real capture, with scores and a timeline |
| `beatlab.py`, `chartlab.py` | Sweeps that score followers against the truth |

A member reads only the `Conductor`: beats, committed chords, keys, sung notes, energy and rests. A new member is a function of the same shape, added to `band.play` and the review page's stems.

## Takes

`data/band/takes/<take>/` holds `performer.wav`, `mix.wav`, one wav per member at its mix level, and `timeline.json`, the band's view beside the truth. `data/band/takes/index.json` lists the takes with their notes and scores.

## Review Page

`review/` plays a take's stems together, each muted on its own, over a timeline of truth against the band: beats, chords heard and played, key, the piano roll of melody, sung notes, harmony, bass and keys, and the drums. Serve the repository root as for the web labs and open `http://127.0.0.1:8765/tools/bandLab/review/`; `?take=<take>` opens one.
