"""Waveform Profiles: the features the lab reads of a recording, worked out once and kept in
`data/listen/profiles/<name>.npz`, so an experiment reads arrays instead of decoding and analyzing again.

    python waveprofile.py                 # the captures and their official audio
    python waveprofile.py salami          # every SALAMI song with audio

Arrays, each named by its clock:
- `frame_*`, every 10 ms: `level` and `band_level` (150 Hz to 4 kHz) in dB, `onset` (log spectral flux).
- `tick_*`, every 50 ms: `periodic` (YIN dip, near 0 where a pitch repeats), `voice` (the strongest pitch salience
  from E3 to C6, against its median).
- `beat_*`, on the tracked beats: `times`, `chroma` and `bass` (NNLS, treble and bass, 12 each), `mfcc` (13),
  `level`, `periodic` (share of ticks under the dip), `voice`, `onset`.
- scalars: `rate`, `duration`, `bpm`, `meter`, `phase` (the beat index of the first downbeat, by chord change),
  `start` (where the music starts, `audiocheck.music_start`).
"""

import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import audiocheck as ac
import barsnap
import field
import salami
import salience as sl
import songsim as ss

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
PROFILES = os.path.join(ROOT, "profiles")
TICK = 0.05
CAPTURES = {
    "new-slang.capture": "captured/The Shins - New Slang.ogx",
    "new-slang.official": "captured/The Shins - New Slang.m4a",
    "at-the-bottom.capture": "captured/At The Bottom Of Everything listen 4.ogx",
    "bruises.capture": "captured/Bruises.ogx",
    "bruises.official": "captured/Bruises.m4a",
    "pardon-me.capture": "captured/Pardon Me.ogx",
    "pardon-me.official": "captured/Pardon Me.m4a",
}


def voice_strength(samples, rate):
    """The strongest pitch salience of each tick from E3 to C6, against the median of those."""
    frame = 4096 if rate > 30000 else 2048
    fft = 2 * frame
    times, mag = sl.spectra(samples, rate, frame, int(TICK * rate), fft)
    sal = sl.salience(mag, rate, fft, harmonics=8)
    grid = sl.pitch_grid()
    band = (grid >= 52) & (grid <= 84)
    peak = sal[:, band].max(axis=1)
    return peak / (np.median(peak) + 1e-12)


def pooled(values, hop, beat_times, reducer=np.mean):
    """[values] on a clock of [hop] pooled over each beat, from one beat to the next."""
    edges = np.append(beat_times, beat_times[-1] + np.median(np.diff(beat_times)))
    out = []
    for a, b in zip(edges[:-1], edges[1:]):
        span = values[int(a / hop):max(int(a / hop) + 1, int(b / hop))]
        out.append(reducer(span) if len(span) else np.nan)
    return np.array(out)


def build(samples, rate):
    level = ac.levels(samples, rate)
    band = ac.band_levels(samples, rate)
    onset = ac.onset_strength(samples, rate)
    periodic = ac.aperiodicity(samples, rate, TICK)
    voice = voice_strength(samples, rate)
    f = ss.analyze(samples, rate)
    beats = f["beats"]
    phase = barsnap.phase_of(f, 4)
    return dict(
        rate=rate, duration=len(samples) / rate, bpm=f["bpm"], meter=4, phase=phase,
        start=ac.music_start(samples, rate),
        frame_level=level.astype(np.float32), frame_band_level=band.astype(np.float32),
        frame_onset=onset.astype(np.float32),
        tick_periodic=periodic.astype(np.float32), tick_voice=voice.astype(np.float32),
        beat_times=beats, beat_chroma=f["treble"], beat_bass=f["bass"], beat_mfcc=f["mfcc"],
        beat_level=pooled(10 ** (level / 10), ac.HOP, beats), beat_onset=pooled(onset, ac.HOP, beats),
        beat_periodic=pooled(periodic < ac.PERIODIC_DIP, TICK, beats),
        beat_voice=pooled(voice, TICK, beats),
    )


def load(name):
    with np.load(os.path.join(PROFILES, name + ".npz")) as data:
        return {k: data[k] for k in data.files}


def make(name, loader):
    path = os.path.join(PROFILES, name + ".npz")
    if os.path.exists(path):
        return name
    samples, rate = loader()
    np.savez_compressed(path, **build(samples, rate))
    return name


def capture(name):
    return make(name, lambda: (field.load(os.path.join(ROOT, CAPTURES[name])), field.RATE))


def salami_song(song):
    try:
        return make(f"salami-{song}", lambda: (salami.audio(song).copy(), salami.RATE))
    except Exception as e:  # noqa: BLE001 - a lab build reports and moves on
        print(song, "failed", e, file=sys.stderr)
        return None


if __name__ == "__main__":
    os.makedirs(PROFILES, exist_ok=True)
    jobs = (salami_song, salami.available()) if sys.argv[1:] == ["salami"] else (capture, list(CAPTURES))
    with ProcessPoolExecutor(8) as pool:
        for done in pool.map(*jobs):
            print(done, flush=True)
