# Mix Lab

The mic and the Play tab of a mix, mirrored in Python: recording a session, its captures playing again through the pedal, and the clips kept of it. The page is the ship's, and decides nothing. A simulated room stands in for the mic and speakers, with a musician who plays each capture as it is written, so a whole session runs without a sound.

## Running

```sh
../../../data/listen/venv/bin/python server.py               # then open http://127.0.0.1:8768/
../../../data/listen/venv/bin/python server.py --speed 8     # the simulated room, eight times faster
../../../data/listen/venv/bin/python server.py --mic         # this computer's mic and speakers
../../../data/listen/venv/bin/python -m unittest             # whole sessions, in a few seconds
```

It runs on the listen lab's venv, set up as [`tools/listenLab`](../../listenLab/README.md) describes. `--mic` needs PipeWire, and headphones keep the click out of the recording.

## Mirrors

| Module | Kotlin |
|---|---|
| `audio_mic.py` | `AudioMic.kt` |
| `mix_session.py` | `MixSession.kt`, and the parts of `ClipLibrary.kt` it uses |
| `mix_timeline.py` | `MixTimeline.kt` |
| `studio_audio.py` | `StudioAudio.kt`, `AudioRecorder.kt`, `MixPedal.kt` |
| `music_player.py` | `MusicPlayer.kt`, `ToneSynth.kt`, `ToneLayer.kt` |
| `waves.py` | `Wave.kt`, `MusicWave.kt`, `ChunkPeaks.kt` |
| `music.py` | The models a mix reads, and the demo music |
| `tap.py` | kampfire's `Tap` and `Messenger` |
| `view/` | `audioMic.kt`, `AudioMicCss.kt`, and `mixPlayer` of `mixFocus.kt` |

`sound_card.py` mirrors nothing: it is the browser's audio, real or simulated. `server.py` joins the models to the page.

## Ahead of the Ship

| Idea | Where |
|---|---|
| A recording ends by itself or when asked. `stop` sets an `ending` that the owner's `capture` was handed, and `capture` decides what is kept | `AudioMic` |
| Without a `capture`, the mic records until it is stopped and keeps it all | `AudioMic` |
| A session stopped in its performance keeps what was played, and one stopped sooner keeps nothing | `MixSession` |
| A session measures the latency from its own count-in, and the pedal is corrected before the first capture. Where the mic does not hear the count, the latest latency stands | `MixSession`, `arrival_of` |
| A mic with no gear rounds its screen to the curve of the card | `mix.css` |
| The time and the status sit on a plate, legible over a loud wave | `mix.css` |
