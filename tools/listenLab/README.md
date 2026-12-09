# Listen Lab

Python experiments behind `logs/bounty/music-analysis-lab.md`. `baseline.py` ports the shipped analysis; the other modules are variants scored against ground truth.

An experiment runs on the dev set and the reference sets; the full set runs at milestones, before a finding goes in the doc. Every step a visit adds is timed and its gain recorded under Cost in the findings doc: the studio's analysis aims for 30 s, and later rounds will choose work by accuracy per millisecond. A lab visit takes on any part of the analysis it finds relevant, not only the items it set out for: key, tempo, beats, sections, chords and tracks lean on one another.

## Feature Design

Music Studio is for composing the music a user wants to play. It is not a transcription service. Listening gives the user a structure to work within and drafts they can edit, and the editor offers a second path to every result.

### MusicWizard

MusicWizard sets up a new music from a recording. Its output is the key, tempo, timing (meter and beat placement), sections and track list, and nothing more.

- Key, tempo and timing come from analysis, and the user confirms or corrects them. These are the analysis's strengths.
- The user defines the sections. The analysis proposes bounds as a starting point, laid over the waveform. The user drags a section's bounds by whole measures, and plays a section back to confirm it holds the part they mean.
- The track list names the tracks the composition starts with.
- The audio is a guide, not a source of notes.

### NoteGen

NoteGen writes notation into a track in MusicEditor. The user records one instrument against a click track, which sets the timing grid, and NoteGen writes the notes it hears. It shares analysis functions with MusicWizard where they overlap. The user corrects the result in the editor, which can also write any part by hand.

- One instrument per recording.
- The click track fixes tempo, meter and bar lines before the recording, so notes land on a known grid.

### Out of Scope

- Sections found without the user.
- Notation from mixed audio. The lab can keep studying it, but no feature depends on it.

### Lab Truth

MuScriptor (large, CC BY-NC 4.0) drafts MIDI of the reference recordings on the workstation, and reviewed drafts serve as note truth. It runs only in the lab: its license and its footprint each keep it out of the app. `truth/review.py` serves the review page.

## Setup

Data and the venv live in `data/listen` (gitignored): `guitarset/` holds the parquet shards of the taohu/guitarset Hugging Face mirror with their decoded cache and features, `salami/` the salami-data-public-master annotations, audio and features, `venv/` the Python. Run with `../../data/listen/venv/bin/python`. `LISTEN_DATA` and `SALAMI_DATA` override the paths. `output/v<build>/` holds the studio's analysis exports of the reference captures, one folder per build; `builds.md` beside this README records each build's scores and observations. `profiles/` holds the Waveform Profiles and their derived arrays, rebuilt by `waveprofile.py` when missing. `refs/` holds the dev set and the reference sets' chart files, written by hand from `docs/chords`, and the truth `reference.py` writes from them. To rebuild from nothing:

```sh
python3 -m venv ../../data/listen/venv && ../../data/listen/venv/bin/pip install numpy scipy soundfile pyarrow matplotlib
./venv/bin/python guitarset.py           # decode audio and labels
./venv/bin/python features.py && ./venv/bin/python nnls.py && ./venv/bin/python meter.py
./venv/bin/python salami.py 150 && ./venv/bin/python sections.py
```

Separation and the deep trackers want more of the venv, and their weights download on first use (Beat This and HTDemucs to the torch and Hugging Face caches, Spleeter's ONNX exports to `data/listen/models`: `csukuangfj/sherpa-onnx-spleeter-2stems` and `Best-Practice/spleeter-4stems-onnx` from Hugging Face):

```sh
../../data/listen/venv/bin/pip install --index-url https://download.pytorch.org/whl/cpu torch torchaudio
../../data/listen/venv/bin/pip install demucs librosa onnxruntime "basic-pitch[onnx]" "git+https://github.com/CPJKU/beat_this.git"
```

`data/listen/wav` holds the reference sets decoded to mono 44.1 kHz WAV, `<song>.capture.wav` and `<song>.official.wav`, for the tools that read files (Beat This, `tempometer.py`). `data/listen/stems` holds HTDemucs stems, `<name>.<stem>.wav`. A profile's vocal shares sit beside it as `<name>.vocal.npz`, and the profiles rebuilt on Beat This's beats as `bt.<name>.npz`.

`ffmpeg` decodes SALAMI's mp3s. MIR-1K unzips into `data/listen/mir1k/MIR-1K` (Hugging Face `AnhP/Mir-1k-use-DJCM-training`), Groove into `data/listen/groove/groove` (`storage.googleapis.com/magentadata/datasets/groove/groove-v1.0.0.zip`); `pip install mido` reads Groove's MIDI.

| Module | Holds |
|---|---|
| `baseline.py` | The shipped analysis, ported |
| `guitarset.py`, `salami.py` | Datasets and their labels |
| `features.py`, `nnls.py` | Cached chroma and onset front ends |
| `sweep.py`, `keylab.py`, `chordkey.py`, `chords.py` | Key |
| `tempolab.py`, `jointmeter.py`, `beats.py`, `meter.py` | Tempo, beats, downbeats, meter |
| `sections.py`, `segment.py`, `laplacian.py`, `viz.py` | Sections |
| `chordlab.py`, `chordfront.py` | Chords |
| `melody.py`, `melodyrun.py`, `yinsweep.py`, `nnlsfine.py`, `mir1k.py`, `voicerun.py`, `salience.py`, `salrun.py`, `salscore.py` | Melody, lone line and voice over accompaniment |
| `drums.py`, `drumrun.py`, `drumnmf.py`, `groove.py`, `drumgate.py`, `drumhpss.py`, `drumshare.py`, `drumstrum.py` | Drums and grooves, in a mix and when there are none |
| `songsim.py` | The whole chain on assembled songs |
| `chainsweep.py` | Chord HMM settings swept on the assembled songs |
| `recpool.py` | Recurrence smoothing and the relative-by-bass rule (both ruled out) |
| `field.py` | The whole chain on one unlabeled clip, printed for checking by ear |
| `fieldviews.py` | Close views of one clip: per-beat chords and bass, bar chroma shares, repeats pooled by whole-bar alignment |
| `letters.py`, `barsnap.py` | How many section letters, and moving bounds onto bar lines |
| `voicenotes.py`, `voicerange.py` | Sung notes in a mix, and keeping the guitar out of them |
| `bassline.py`, `basssplit.py`, `basslow.py`, `voicebass.py`, `voiceharm.py`, `voicebassguitar.py` | The bass line, its re-plucks, its octave, and staging it before the voice |
| `reference.py` | Truth for a reference set: the chart aligned to the official audio, carried onto the capture |
| `audiocheck.py` | Whether a recording holds music, and where the music starts |
| `sectionnames.py` | Section names by place, scored on SALAMI's functions |
| `waveprofile.py` | Waveform Profiles: each recording's features on three clocks, kept in `data/listen/profiles` |
| `musicprofile.py` | Music Profiles: a song's facts shaped like a `MusicSheet`, with sources, truth against heard |
| `devset.py` | The dev set of SALAMI songs for quick runs |
| `bounds.py` | Section bounds and letters, method against method, and names end to end |
| `builds.py` | Scores each studio build's exports in `data/listen/output/v<build>` against the reference sets |
| `score.py` | Scores |
| `tempometer.py` | Tempo and meter: the joint comb with the beat's own repetition required |
| `beatthis.py` | Beat This as the beat and downbeat tracker, and profiles rebuilt on its beats |
| `ghosts.py` | The music's end, and edge sections of one name joined |
| `stems.py`, `spleeter.py` | Separation: HTDemucs stems, and Spleeter's 2- and 4-stem ONNX models |
| `vocals.py` | The vocal share from Spleeter as a section cue: unsung sections named Instrumental, steps in the voice as bounds |
| `vocalmelody.py`, `stemnotes.py` | The sung line and sung notes read from the vocal stem, and Basic Pitch on it |
| `drumstem.py` | Drums read from the 4-stem drum stem |
