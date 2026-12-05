"""When a bass guitar is present (energy from 30 to 78 Hz at least 0.05 of that from 82 to 330 Hz), read the bass from
the E1 dictionary and quiet the harmonics of every bass note, not only those below the voice's floor. MIR-1K at 0 dB,
clips that pass the check only, fixed 0.25 s windows, no chord prior: does it cost the singing?"""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import basslow as BL
import features
import melody as me
import mir1k
import nnls as nn
import salience as sa
import voiceharm as vh

SETTINGS = [None, (48, 0.5), (49, 0.5), (51, 0.5), (999, 0.5)]


def low_share(sp):
    hz = np.arange(sp.mag.shape[1]) * 44100 / 16384
    e = sp.mag ** 2
    return float(e[:, (hz >= 30) & (hz < 78)].sum() / (e[:, (hz >= 82) & (hz < 330)].sum() + 1e-12))


def one(clip):
    sa.LOW_MIDI = 48.0
    samples = mir1k.mix(clip, 0)
    sp = features.Spectra(samples, 44100, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    share = low_share(sp)
    if share < 0.05:
        return None
    ref_t, ref_m = mir1k.pitch(clip)
    ref = me.segment(ref_t, ref_m, min_duration=0.1, jump=0.6)
    nn.LOW_MIDI, nn.NOTE_LOW = 24, 28
    notes, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(sp.mag, 44100, 16384)), 0.8)
    edges = np.arange(0, len(samples) / 44100, 0.25)
    frames = np.clip(np.round((edges - 4096 / 44100) / sp.hop_seconds).astype(int), 0, len(act) - 1)
    w = np.stack([act[a:max(a + 1, c)].mean(0) for a, c in zip(frames[:-1], frames[1:])])
    bass = BL.bass_path(w, notes, [None] * (len(edges) - 1), top=55, bonus=0.0)
    times, mag = sa.spectra(samples, 44100)
    out = {}
    for s in SETTINGS:
        m = mag if s is None else vh.quieted(mag, 44100, times, edges, bass, 8, s[1], s[0])
        out[s] = me.note_f(vh.melody_notes(m, 44100, times), ref, 0.05)[0]
    return out


if __name__ == "__main__":
    clips = mir1k.clips()[::5]
    with mp.Pool(12) as pool:
        res = [r for r in pool.map(one, clips) if r]
    print(len(res), "of", len(clips), "clips sound below a guitar")
    for s in SETTINGS:
        label = "none" if s is None else f"below midi {s[0]} kept at {s[1]}"
        print(f"{label:24s} note F {np.mean([r[s] for r in res]):.3f}")
