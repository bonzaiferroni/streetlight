# Cancel Lab

Python experiments behind accompaniment cancellation: removing a backing the app itself played from what the mic heard, for the Mix and for `NoteListener`. Findings are in `notes.md`.

## Setup

The lab runs on the listen lab's venv and its MIR-1K data, as `tools/listenLab/README.md` sets up. Audio is written to `data/cancel` (gitignored).

```sh
../../data/listen/venv/bin/python run.py              # 10 minutes or so: 12 clips, bleed at 0 and -10 dB
../../data/listen/venv/bin/python run.py 4 0          # 4 clips, bleed level with the voice
../../data/listen/venv/bin/python real.py <backing.wav> <mic.wav> [lead seconds]
```

## Modules

| Module | Holds |
|---|---|
| `room.py` | Simulated captures: speaker, room, mic clock and noise, each part known apart from the mix |
| `cancel.py` | The methods: the fit, the drift finder, the tracker of a wobbling delay, an adaptive filter and the mask |
| `run.py` | Scores every method in every setup, and writes the audio of the first clip |
| `real.py` | Cleans a real recording of a known backing, without a calibration |
| `gather.html`, `gather.js`, `gather-worklet.js`, `gather.css` | The page that records takes |
| `gather.py` | Serves the page, finds its latency and keeps its takes |
| `takes.py` | Fits each take and scores it on its silent replay |

## Gathering Takes

```sh
../../data/listen/venv/bin/python gather.py     # then open http://127.0.0.1:8767/cancelLab/gather.html
../../data/listen/venv/bin/python takes.py      # scores every take, or those whose name holds the argument
```

A take is a click, layer 1 recorded over it, and layer 2 recorded over layer 1 as the mic heard it, bleed included. The same output then plays again while the performer is silent, so the mic holds the bleed alone. The mic stays where it is from the latency measurement to the end of the replay. One worklet plays and records, so frame n of `output.wav` was played as frame n of `mic.wav` was heard.

A take is a folder of `data/cancel/takes`:

| File | Holds |
|---|---|
| `mic.wav`, `output.wav` | The performance as the mic heard it, and everything the page played |
| `replay.wav` | The mic during the silent replay |
| `sweep-mic.wav`, `sweep-output.wav` | The latency measurement |
| `take.json` | Tempo, stage frames, latency, levels, skipped audio and the mic's settings |

`gather.html?simulate` replaces the mic with the page's own output, filtered and delayed, and an oscillator as the performer.

The page reads the latency from each take's own count-in, and plays the replay again, up to three times, when the browser drops the mic. A dropout shows as a stretch of exact silence.

## Other Recordings

A recording made outside the page goes through `real.py`. A setup needs two recordings: the backing alone, whose cut is the bleed removed, and the backing with a performer, to listen to. The performer stays silent for the lead seconds. The mic stays where it is through a recording.

```sh
pw-record --rate 48000 --channels 1 alone.wav &
sleep 1; pw-play backing.wav; kill %1
```

Echo cancellation, noise suppression and automatic gain must be off on the input.

## Scores

| Column | Meaning |
|---|---|
| lead cut, cut | dB of error removed in the lead-in, and after it. Harm to the voice counts as error |
| worst | The lowest cut of any clip |
| pitch | Share of the voice's frames where the app's YIN reads the same pitch as from the voice alone |
| false | Share of the silent frames where it reads a pitch |
