"""Moving section bounds onto bar lines: a novelty peak lands a few beats off the true start (early where chords are
pushed ahead of the bar, late where the long kernel lags). Compares the raw peak, the nearest downbeat, the next
downbeat, and the downbeat within a bar of the peak where the bar before and the bar after differ most. SALAMI hit
F at ±0.5 s and ±3 s against annotator 1's large-scale bounds."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import beats as bt
import letters as L
import salami
import segment as sg

CACHE = L.CACHE
RULES = ("raw", "nearest", "forward", "contrast", "near contrast")


def phase_of(f, meter):
    change = bt.chord_change(f["chroma"])
    return int(np.argmax([change[p::meter].mean() for p in range(meter)]))


WINDOW_BARS = 2


def contrast_at(f, beat, meter):
    """How unlike the bars before beat are the bars from it, by chroma and standardized timbre."""
    n = len(f["beats"])
    w = meter * WINDOW_BARS
    lo, hi = max(0, beat - w), min(n, beat + w)
    if beat - lo < meter or hi - beat < meter:
        return -np.inf
    c, m = f["chroma"], sg.standardize(f["mfcc"])
    unit = lambda v: v / (np.linalg.norm(v) + 1e-9)
    dc = 1 - unit(c[lo:beat].mean(0)) @ unit(c[beat:hi].mean(0))
    dm = 1 - unit(m[lo:beat].mean(0)) @ unit(m[beat:hi].mean(0))
    return dc + dm


def snapped(f, peaks, rule, meter=4):
    n = len(f["beats"])
    phase = phase_of(f, meter)
    downs = [i for i in range(n) if (i - phase) % meter == 0]
    out = []
    for p in peaks:
        if rule == "raw":
            out.append(p)
        elif rule == "nearest":
            out.append(min(downs, key=lambda d: abs(d - p)))
        elif rule == "forward":
            out.append(next((d for d in downs if d >= p), n - 1))
        elif rule == "near contrast":
            near = [d for d in downs if abs(d - p) <= meter // 2]
            out.append(max(near, key=lambda d: contrast_at(f, d, meter)) if near else p)
        elif rule == "contrast":
            near = [d for d in downs if abs(d - p) <= meter]
            out.append(max(near, key=lambda d: contrast_at(f, d, meter)) if near else p)
    return sorted(set(out))


def one(song):
    f = dict(np.load(os.path.join(CACHE, song + ".npz")))
    ref = salami.uppercase(song)
    if ref is None or len(f["beats"]) < 64:
        return None
    ref_b = sg.ref_boundaries(ref, float(f["duration"]))
    peaks = L.boundaries(f)
    meter = int(f["meter"])
    out = {}
    for rule in RULES:
        est = f["beats"][snapped(f, peaks, rule, meter)]
        out[(rule, 0.5)] = sg.hit_f(est, ref_b, 0.5)[0]
        out[(rule, 3)] = sg.hit_f(est, ref_b, 3.0)[0]
    return out


if __name__ == "__main__":
    songs = [s[:-4] for s in sorted(os.listdir(CACHE))]
    with mp.Pool(12) as pool:
        res = [r for r in pool.map(one, songs) if r]
    print(len(res), "songs")
    for rule in RULES:
        print(f"{rule:13s} F@0.5s {np.mean([r[(rule, 0.5)] for r in res]):.3f}  F@3s {np.mean([r[(rule, 3)] for r in res]):.3f}")
