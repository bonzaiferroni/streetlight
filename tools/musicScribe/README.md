# MusicScribe

MusicScribe writes an authoritative transcription of a recording: the notation and our general understanding of the song. It runs on the workstation and is not part of the app.

## Relation to the Listen Lab

MusicScribe runs parallel to the studio's listen path, with the same inputs and similar outputs. Its input file holds what a user gives MusicWizard: the sections, the tracks, and what the audio cannot tell, such as the capo. Its output is what MusicWizard, MusicEditor, and the user's own input and editing reach together: the song's notation and its key, tempo, meter and form.

The listen lab (`tools/listenLab`) measures the app's analysis against this output. The lab guides the analysis so it can assist the user, and a gap will always remain for the user to close. Refining the features the lab targets makes it easy for the user to reach that end state as they envision it.

## Folders

`input/` and `output/` are gitignored.

```
input/my-song.m4a         the recording (m4a, mp3, wav, flac, ogg, opus, aac)
input/my-song.md          optional: what the user gives
output/my-song/
    my-song.md            the song in our format (docs/songs)
    my-song.mid           quantized MIDI on the bar grid, for a DAW
    my-song.raw.mid       MIDI at the performance's timing
    my-song.notes.json    every note in seconds, with the beat grid
    my-song.musicxml      the engraved score
    my-song.krn           the score as **kern, for reading in text
    my-song.scribe.json   the build, models, settings, hashes and timings
    stems/<Track>.ogg     the recording's part for each track, as far as separation isolates it
```

## The Input File

A partial song file in our format. Every line is optional, and a line given overrides what MusicScribe finds.

```
# Pardon Me
Incubus

Key: D Major
Time: 4/4
Tempo: 108
Capo: 1
Downbeat: 0.51
Arrangement:
    Intro: 8
    Verse 1: 16
    Chorus: 16
    Verse 2: 16
    Chorus

## Guitar (Chords)
-instruments: clean_electric_guitar, distorted_electric_guitar
## Vocals (Melody)
## Bass (Melody)
## Drums (Drums)
```

- `Key` is the written key, as played with the capo. The notation is written as played: chords as shapes, and every pitch a capo lower than it sounds.
- `Tempo` near the detected tempo times a power of two rescales the tracked beats, which keeps the tempo map. Any other tempo replaces the detected one with a constant tempo.
- `Downbeat` is the time in seconds where bar 1 begins. The arrangement counts its bars from there.
- `Arrangement` lists the sections in play order, with bars where a section first plays. A section played again is named alone, and its notation is that of its first play. Without an arrangement, the song is one section, `Song`.
- A track heading names its type. A track takes the instruments its `-instruments` line names, or those its name suggests (voice, guitar, bass, keys, drums, ...). Without tracks, MusicScribe makes one for each instrument present. `muscriptor list-instruments` names the instruments.

## The Process

1. MuScriptor (large, bfloat16, guidance 2) transcribes the notes and names their instruments.
2. Beat This, through MuScriptor, finds the beats, meter and first downbeat. The input's tempo, meter and downbeat correct the grid.
3. MuScriptor writes the raw and the quantized MIDI.
4. MuseScore 4 engraves the quantized MIDI as MusicXML, and Verovio converts it to **kern.
5. HTDemucs 6s separates the recording into vocals, drums, bass, guitar, piano and other, and each track takes the stem most of its instruments fall in. A stem holds a whole family: two guitars share the guitar stem, and a synth falls in other.
6. MusicScribe writes the song file. The key is found from the notes, the chords from each beat's notes against triad templates, a melody line takes the highest note at each onset (the lowest for a bass), and drums go on a sixteenth grid.

A recording is skipped when its output is current: the same build, recording and input file. `BUILD` in `scribe.py` counts changes to what MusicScribe writes; a raise rewrites every output on the next run. The transcription is kept in `output/<name>/.transcription.json` and reused while the recording and model settings hold, so a rerun takes seconds.

## The Section Player

`python3 sections.py` serves http://localhost:8766, which lays each output's arrangement over its recording. A section plays exactly its bars, with an optional lead-in bar, loop and click on the beat grid, from the mix or any track's stem. Each bar shows its number and chords, and clicking a bar plays from it. It checks an input's arrangement by ear: change `input/<song>.md`, rerun `scribe.py`, and reload.

## Setup

```
python3 -m venv venv
venv/bin/pip install --extra-index-url https://download.pytorch.org/whl/cu128 muscriptor verovio soundfile demucs
venv/bin/python scribe.py [--force] [name ...]
```

The MuScriptor weights are gated on Hugging Face (CC BY-NC 4.0): accept the license on the model page and log in with `hf auth login`. They download to `$HF_HOME`, `~/models/huggingface` by default. MuseScore 4 is the extracted AppImage at `~/apps/musescore/squashfs-root/AppRun`, or `$MUSCRIPTOR_MUSESCORE`. `ffmpeg` decodes the recording. A song takes about its own length on the RTX 3060.
