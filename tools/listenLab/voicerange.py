"""Keeping the guitar out of the sung line: the salience melody's lowest pitch raised from E2 toward a voice's range,
and its voicing share raised, scored as voicenotes.py does, at 0 dB where the accompaniment is as loud as the voice."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import melody as me
import mir1k
import salience as sa

SETTINGS = [(40, 0.5), (48, 0.5), (52, 0.5), (40, 0.7), (48, 0.7), (48, 0.9)]


def one(clip):
    ref_t, ref_m = mir1k.pitch(clip)
    ref = me.segment(ref_t, ref_m, min_duration=0.1, jump=0.6)
    samples = mir1k.mix(clip, 0)
    out = {}
    for low, voicing in SETTINGS:
        sa.LOW_MIDI = float(low)
        t, m, _ = sa.melody(samples, 44100, voicing=voicing, harmonics=6, alpha=0.6)
        est = me.segment(t, m, min_duration=0.1, jump=0.6)
        out[(low, voicing)] = (me.note_f(est, ref, 0.05)[0], float(np.mean(~np.isnan(m))))
    return out


if __name__ == "__main__":
    clips = mir1k.clips()[::5]
    with mp.Pool(12) as pool:
        res = pool.map(one, clips)
    voiced_ref = np.mean([np.mean(~np.isnan(mir1k.pitch(c)[1])) for c in clips])
    print(len(res), "clips, labeled voiced share", round(float(voiced_ref), 2))
    for s in SETTINGS:
        print(f"low midi {s[0]} voicing {s[1]}: note F {np.mean([r[s][0] for r in res]):.3f}, voiced {np.mean([r[s][1] for r in res]):.2f}")
