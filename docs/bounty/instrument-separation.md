# Instrument Separation for Audio-to-Notation

Dec 7, 2026 · Rustbeard

## Overview

Splitting a mix into instruments is an established research field, and pitch alone is known to be too weak a cue. Systems that work combine pitch with timbre, envelope and continuity.

The field goes by a few names:

- **Music source separation (MSS)**: recovering each instrument's audio, or stem, from the mix.
- **Multi-instrument transcription (AMT)**: going from audio straight to notes labelled by instrument.
- **Multi-pitch streaming**: assigning each detected pitch to the voice it belongs to. This is the closest match to the current approach.

All three build on Bregman's **auditory scene analysis**, the study of how the ear groups sound into streams. Its main grouping cues are common onset, harmonicity, a shared spectral envelope, and continuity of pitch and timbre.

## Techniques

The techniques fall into three families. Deep models give the best quality, and classical DSP is cheap and easy to inspect.

| Technique | Family | What it is | Used for | Cost |
| --- | --- | --- | --- | --- |
| HTDemucs | Deep separation | Hybrid network that works on both the waveform and the spectrogram | Splitting a mix into vocals, bass, drums and other | Heavy; runs in the browser through ONNX Runtime Web |
| BS-RoFormer / Mel-RoFormer | Deep separation | Transformer working on frequency bands of the spectrogram | Highest-quality vocal and instrument stems | Heavy |
| Open-Unmix | Deep separation | Smaller recurrent spectrogram-mask model | Simple four-stem baseline | Moderate |
| MT3 | Multi-instrument transcription | Transformer that outputs notes labelled by instrument, like MIDI | Audio to notes and instruments in one step | Heavy |
| Basic Pitch | Transcription | Small CNN that detects polyphonic notes and pitch bends | Transcribing each stem after separation | Light; built for the browser |
| HPSS | Classical DSP | Median filters along time and along frequency of the spectrogram | Pulling drums (percussive) away from pitched parts (harmonic) | Very light |
| NMF | Classical DSP | Factors the spectrogram into spectral templates and when each is active | Learning one template per instrument and tracking it | Light to moderate |
| Multi-pitch estimation + streaming | Classical DSP | Finds every pitch in each frame, then clusters pitches into voices by timbre and continuity | Voice assignment where instruments share a pitch range | Light |

The usual pipeline separates first and then transcribes each stem. MT3 skips separation, at the cost of being much harder to adapt.

## Continuity as a grouping cue

Continuity holds up well. It is one of auditory scene analysis's core cues, and multi-pitch streaming relies on it (Duan, Han & Pardo).

- A melodic line tends to stay in its register and move in small intervals.
- An instrument's timbre stays fairly stable from one note to the next.
- Note durations and rhythm patterns repeat inside a part.
- Assigning a note means asking which existing stream it continues best, scored on pitch distance, timbre distance and gap in time.

The raw waveform carries little of this directly. The useful features sit in the time-frequency picture, an STFT or a CQT.

## Distinguishing features per instrument

Each instrument leaves its own signature in pitch movement, spectral shape and envelope. The voice and lead guitar can share a range, so they get the most cues.

| Instrument | Pitch behaviour | Spectral shape | Envelope | Strongest tell |
| --- | --- | --- | --- | --- |
| Voice | Smooth glides between notes; irregular vibrato | Formants shift as vowels change; nearly perfectly harmonic | Free: swells, holds, fades | Moving formants and broadband consonant noise (s, t, k) between notes |
| Lead guitar | Fret-step jumps; bends start from a fixed pitch; regular vibrato | Fixed resonances from body and pickups; distortion fills upper partials | Sharp pluck attack, then decay; distortion flattens dynamics | Pick transient plus fixed spectral envelope |
| Bass guitar | Low register, mostly stepwise or root movement | Strong fundamental; partials run slightly sharp (inharmonicity) | Pluck attack, fairly fast decay | Inharmonicity in a low register |
| Chords | Several pitches together | Pitches share one timbre template | Common onset across all notes | Simultaneous onset of 3 or more harmonic series |
| Drums | Little or no definite pitch | Noisy, inharmonic, broadband | Very sharp onset, short decay | Removed up front by HPSS |

## Feature set and pipeline

Track timbre and envelope features for every note alongside pitch, and use them in stream assignment.

| Feature | What it measures | Separates best |
| --- | --- | --- |
| Spectral centroid | Brightness of the sound | Distorted guitar vs voice vs bass |
| Spectral flux | How fast the spectrum changes | Onsets and consonants |
| MFCCs | Overall spectral envelope, i.e. timbre | General instrument identity |
| Attack time | Rise from onset to peak | Plucked strings vs voice |
| Harmonic-to-noise ratio | Share of energy in harmonics vs noise | Voice consonants, drums |
| Inharmonicity | How far partials stray from whole-number multiples | Bass and guitar strings vs voice |
| Pitch trajectory and vibrato | Glide shape and vibrato regularity | Voice vs guitar |

A suggested pipeline:

1. Run HPSS to remove drums and keep their onsets for rhythm.
2. Run multi-pitch estimation on the harmonic part.
3. Extract the features above for each detected note.
4. Group notes that share an onset into chords.
5. Assign the remaining notes to streams by pitch continuity plus timbre distance.
6. Optionally, check the results against a deep separation model (HTDemucs or a RoFormer) where cost allows.
