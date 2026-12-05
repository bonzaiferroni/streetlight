"""Sung notes in a mix: the salience melody (6 harmonics, decay 0.6) cut into notes where its pitch moves, scored on
MIR-1K against its labeled pitch cut by the same rule (a proxy; MIR-1K labels pitch, not notes). Onsets within 50 and
100 ms, pitch within half a semitone."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np
from scipy.ndimage import median_filter

import melody as me
import mir1k
import salience as sa

RATIOS = (5, 0)
SETTINGS = [(0.6, 0.05, 1), (0.6, 0.1, 1), (1.0, 0.1, 1), (0.6, 0.1, 5), (1.0, 0.1, 5), (1.0, 0.15, 5)]


def notes_of(times, midi, jump, min_duration, smooth):
    if smooth > 1:
        voiced = ~np.isnan(midi)
        filled = np.where(voiced, midi, 0.0)
        midi = np.where(voiced, median_filter(filled, size=smooth), np.nan)
    return me.segment(times, midi, min_duration=min_duration, jump=jump)


def one(clip):
    ref_t, ref_m = mir1k.pitch(clip)
    ref = me.segment(ref_t, ref_m, min_duration=0.1, jump=0.6)
    out = {}
    for ratio in RATIOS:
        samples, rate = mir1k.mix(clip, ratio), 44100
        times, midi, _ = sa.melody(samples, rate, harmonics=6, alpha=0.6)
        for s in SETTINGS:
            est = notes_of(times, midi, *s)
            out[(ratio, s, 0.05)] = me.note_f(est, ref, 0.05)[0]
            out[(ratio, s, 0.1)] = me.note_f(est, ref, 0.1)[0]
    return out


if __name__ == "__main__":
    clips = mir1k.clips()[::5]
    with mp.Pool(12) as pool:
        res = pool.map(one, clips)
    print(len(res), "clips")
    for ratio in RATIOS:
        for s in SETTINGS:
            print(f"+{ratio} dB jump {s[0]} min {s[1]} s smooth {s[2]}: note F "
                  f"{np.mean([r[(ratio, s, 0.05)] for r in res]):.3f} @50ms, {np.mean([r[(ratio, s, 0.1)] for r in res]):.3f} @100ms")
