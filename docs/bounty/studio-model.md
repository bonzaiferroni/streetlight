# Studio Model

The ideas the studio carries forward: what it is for, how it is built, and the terms that guide the work. Items are added as they are decided, and work moves to its own bounty once it is taken up.

## Purpose

A music composition tool for recordings made without professional equipment, such as a phone or PC mic of unknown quality. Post-processing brings a capture closer to something worth sharing. It need not be studio-grade, but it uses whatever techniques are available to let the musical expression shine.

## Model

- **In the browser.** Recording, analysis, processing and mixing run in the browser. A KMP library does the heavy lifting.
- **PCM throughout.** Audio is captured raw from the mic through an `AudioWorklet` and held as float PCM, one `FloatArray` per channel. It is encoded only to save or upload.
- **One clock.** Recording and playback share one `AudioContext` (`StudioAudio`), so captures and playback line up.
- **Window.** The lanes show a window of the timeline, which the timeline overview marks as a region. The window follows the cursor through playback and recording, advancing so a fifth of its span lies ahead, and rescales only when asked.
- **Framing.** The user sets a time signature, and states the chords they will play and the lyrics they will sing. The editor displays these.
- **Click track.** It either counts off and goes silent, or plays through the capture like a metronome.
- **Audio profile.** The click's waveform is known exactly, so comparing it with what the mic records gives the latency and an acoustics model of the speaker, room and instrument. Later processing uses that model.

### Limits of the Profile

The click travels speaker → room → mic, but the instrument travels only room → mic. A single loop cannot separate the speaker's response from the mic's. Correcting a capture by the whole loop would undo a speaker colour the instrument never passed through.

The loop gives reliable latency, room decay and noise floor. Tone correction leans on general mic profiles and gentle EQ.

## Where It Stands

The studio lives at `/studio` (`StudioRoute`, `viewStudio`, `StudioEditor`), in the lazy `AppSection.Studio` chunk.

- **Services.** `StudioAudio` holds the shared `AudioContext`. `AudioRecorder` captures from the mic through a worklet. `AudioPlayer` plays `PlacedPcm` from the cursor.
- **Samples.** `AudioSample` holds `id`, `name`, `durationSeconds`, `startSeconds`, `isMuted` and `filters`. The editor keeps the original PCM in `sampleMap` and the filtered PCM, which plays and draws, in `filteredMap`. Samples live only in memory and are lost on reload.
- **Filters.** `AudioFilter` is a sealed interface of toggles applied in a fixed order: low cut (80 Hz), noise reduction (spectral gating, with the noise learned from the sample's quietest moments) and normalize (-16 dB, peaks below -1 dB). They are switches in a popover on each lane.
- **Timeline.** One strip pulls double duty: the region places the window within the whole composition, and the handle places the cursor within the window, in line with the lanes. Dragging the region moves the window; pressing elsewhere moves the cursor.
- **Lanes.** Each lane is a canvas across the window, with a void div marking the sample's extent. A sideways drag of 8 px moves the sample; `touch-action: pan-y` leaves vertical swipes to scroll. One cursor line overlays every lane.
- **Live lane.** While recording, `BlockPeaks` gathers each block's peaks and the lane draws only the new columns each frame. Captures start at the cursor.
- **Cursor.** It keeps its own store, so per-frame moves do not copy the editor's state.
- **Waveforms.** `PcmSample` reads peaks through a `PeakSummary` built on first use, so a redraw costs about one step per column.
- **Calibration.** It records a second of silence, plays a 3-second sweep from 20 Hz to 20 kHz, and measures an `AcousticProfile`: latency, noise floor, dynamic range, rumble, hiss, hum, RT60, C50, peak, and any browser processing.

## Findings

From calibrating two mics (a USB condenser and an eMeet C950 webcam) in the same room:

- **Latency varies between captures** of the same mic (148 then 131 ms), so it changes each time a stream starts. It should be checked on every capture, such as by the count-in.
- **Reverb measures consistently** across mics (about 0.4 to 0.44 s), which suggests the RT60 measurement is sound.
- **Clarity (C50) is the mic's**, not its placement: 12.5 against 7.7 dB from the same position. The condenser rejects more of the room.
- **Most noise lies between 120 Hz and 4 kHz**, outside the rumble and hiss bands. Room noise, such as the nearby highway, varies moment to moment.
- **One second of lead-in is fragile**: a single noise event moved the webcam's floor by 11 dB.
- **Noise compares fairly only relative to the sweep level**, since the mics' sensitivities differ.

## Next

- **Rescaling.** Nothing changes the window's span yet. Fit all, zoom in and zoom out are wanted.
- **Input level meter**, from the live peaks, with a warning on clipping.
- **Latency compensation**: shift each new sample earlier by the measured latency.
- **Profile upkeep**: a mid-band noise level (120 Hz to 4 kHz), the noise floor as a median over short windows, and how far the hum peak stands out rather than yes or no. Turn the profile into plain advice for the user.
- **Click track and count-in**, then framing: time signature, chords and lyrics, with time and measure rulers on the timeline. Rulers are drawn by canvas; the region and handle stay DOM.
- **Overdub**: recording over playback. Record currently stops playback.
- **Performance**: cache an `AudioBuffer` per filtered PCM rather than rebuilding on every play, and run filters in a Web Worker, which suits the KMP library.
- **Samples**: rename, delete, live mute during playback, and saving.

### Open Questions

- **`SettingTap`**, the private tap in `StudioEditor` that hands writes to a function: is there a more established shape, and should it become a utility in `kampfire.model`?
- **Names.** `AppSection.Studio`, the lazy chunk, shares its name with the studio screen.
- **Panel width.** The cursor overlay repeats the track's panel width and gap (`--unit-16` plus `--unit-1`); a change to one must change both.

## Capture

Under consideration, not yet decided.

- **Calibration per session.** One sweep at the start of a session measures latency, the IR and the noise floor. It is repeated when the devices change (`devicechange`), not on every capture.
- **Latency check per capture.** The count-in clicks are cross-correlated against the capture to confirm the session's latency.
- **Headphones.** With headphones the click never reaches the mic, so there is no loop to measure. Calibration then needs the speakers, or falls back to a typical latency.
- **Pickup.** A note may lead the first measure (an anacrusis), so a capture is trimmed to keep it rather than cut at the downbeat.

## Terms

The terms below guide the work. Labels the user sees favor recognizable words, such as "low cut", "noise reduction" and "normalize", over the technical terms behind them.

### Studio

| Term | Meaning |
|---|---|
| Capture | Any recording pass |
| Sample | A capture kept as audio in the composition |
| Stimulus | A known signal the studio plays, such as the sweep or the click |
| Response | What the mic records of a stimulus |
| Calibration | A capture that turns a stimulus and its response into an acoustic profile, apart from sample capture |
| Acoustic profile | The latency, impulse response and noise floor of the setup |

### Timing

| Term | Meaning |
|---|---|
| Round-trip latency | The delay from output to speaker, through the air, and from mic back to input |
| Cross-correlation | Sliding a known signal along a recording to find where it matches best; gives the latency |
| Latency compensation | Shifting a capture earlier by the measured latency |
| Onset / transient detection | Finding where notes and clicks begin |
| Count-in | Bars of click before the capture begins |
| BPM, beat grid | The tempo, and the beats laid over the timeline |
| Quantization | Moving events onto the beat grid |

### Acoustics

| Term | Meaning |
|---|---|
| Impulse response (IR) | The loop's response to a single impulse |
| Frequency response, transfer function | The IR's spectrum: how much each frequency is boosted or cut |
| Deconvolution | Dividing the known signal out of the recording to recover the IR |
| Exponential sine sweep | The standard signal for measuring an IR, with energy across the whole spectrum |
| RT60 | The time for the room's reverb to decay by 60 dB |
| Early reflections | The first echoes off nearby surfaces |
| Dereverberation | Reducing the room's reverb in a capture |

### Cleanup

| Term | Meaning |
|---|---|
| Noise floor, noise profile | The level and spectrum of the background, learned from silence such as the count-in |
| STFT / FFT | The short-time spectrum the frequency-domain processing works on |
| Spectral gating | Noise reduction that lowers each frequency bin below the noise profile |
| High-pass filter | Removes rumble below the music |
| DC offset | A constant shift of the waveform from zero |
| EQ | Shaping the frequency balance |
| Compression, limiter | Narrowing dynamic range, and capping peaks |
| Loudness normalization (LUFS) | Matching perceived loudness to a target |
| De-clipping | Rebuilding peaks the mic or input cut off |
| Echo cancellation, bleed removal | Subtracting the known click from the capture |

### Musical

| Term | Meaning |
|---|---|
| Pitch detection (YIN) | Finding the pitch sung or played |
| Key, chord recognition | The tonal centre, and the chords heard |
| Forced alignment | Placing known lyrics on the audio where they are sung |
