"""Chord smoothing by recurrence (after Cho & Bello 2011): each beat's chroma joined with the beats the recurrence
matrix says repeat it, with no sections needed; and a relative-pair rule, where a minor chord gives way to its
relative major when the bass sits on the major's root. Scored on the assembled songs (true grid)."""

import multiprocessing as mp

import numpy as np

import chordlab as cl
import laplacian as lp
import songsim as ss


def smoothed(f, weight=1.0, k=None):
    r = lp.recurrence(f["chroma"], k=k)
    np.fill_diagonal(r, 0)
    share = r / np.maximum(1, r.sum(axis=1, keepdims=True))
    out = dict(f)
    out["treble"] = cl.unit(f["treble"]) + weight * share @ cl.unit(f["treble"])
    out["bass"] = cl.unit(f["bass"]) + weight * share @ cl.unit(f["bass"])
    return out


def relative_by_bass(f, chords):
    """chords (majmin index per beat) with each minor turned to its relative major where the beat's bass peaks on
    the major's root."""
    out = chords.copy()
    bass_root = f["bass"].argmax(axis=1)
    for i, c in enumerate(chords):
        root, minor = divmod(int(c), 2)
        if minor and bass_root[i] == (root + 3) % 12:
            out[i] = ((root + 3) % 12) * 2
    return out


def one(args):
    pair, rotation = args
    samples, parts = ss.assemble(pair, rotation)
    f = ss.analyze(samples, true_beats=np.array([t for p in parts for t in p[4]]))
    true_peaks = [int(np.argmin(np.abs(f["beats"] - p[1]))) for p in parts[1:]]
    kw = dict(temperature=0.05, stay=0.5, key_by_letter=True)
    out = {}
    base = ss.chart(f, true_peaks, list(ss.FORM), pool=False, **kw)
    out["alone"] = ss.score_chart(f, base, parts)
    out["alone, relative by bass"] = ss.score_chart(f, relative_by_bass(f, base), parts)
    for w in (0.5, 1.0, 2.0):
        c = ss.chart(smoothed(f, w), true_peaks, list(ss.FORM), pool=False, **kw)
        out[f"recurrence {w}"] = ss.score_chart(f, c, parts)
        out[f"recurrence {w}, relative by bass"] = ss.score_chart(f, relative_by_bass(f, c), parts)
    return out


if __name__ == "__main__":
    jobs = [(p, r) for p in ss.PAIRS for r in range(6)]
    with mp.Pool(10) as pool:
        res = pool.map(one, jobs)
    for k in res[0]:
        print(f"{k:36s}", round(float(np.mean([r[k] for r in res])), 3))
