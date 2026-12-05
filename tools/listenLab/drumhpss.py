"""Drums in a mix: the three fixed templates must explain everything, so a guitar's strums go to the snare. Two cures
that should hold on any song, alone and together: harmonic/percussive separation first (Fitzgerald 2010: sustained
partials run along time, hits along frequency; a soft mask keeps the percussive), and free components in the NMF to
take what is not a drum. Groove test pieces alone and under GuitarSet comp takes, onset F per drum at the studio's
thresholds; and GuitarSet alone, where every hit found is false."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np
from scipy.ndimage import median_filter

import drums as dr
import guitarset

T = np.load(os.path.join(dr.DATA, "..", "templates.npz"))
W, LABELS = T["w"], T["labels"]
PICK = {"kick": ("act", 1.0), "snare": ("rise", 1.0), "hat": ("rise", 0.5)}
CONFIGS = [("plain", False, 0), ("free 4", False, 4), ("free 8", False, 8), ("split", True, 0), ("split, free 4", True, 4)]
MIXES = [("drums alone", None), ("drums level with guitar", 0.0), ("drums 6 dB under guitar", -6.0)]


def percussive(mag, size=17):
    harmonic = median_filter(mag, size=(size, 1))
    perc = median_filter(mag, size=(1, size))
    return mag * perc ** 2 / (perc ** 2 + harmonic ** 2 + 1e-12)


def hits_of(samples, split, free, rate=44100):
    times, hertz, mag = dr.spectrogram(samples, rate)
    if split:
        mag = percussive(mag)
    v = (mag @ dr.band_matrix(hertz)).T
    h, _ = dr.nmf_activations(v, W, free=free)
    out = {}
    for c, (kind, delta) in PICK.items():
        act = h[: len(LABELS)][LABELS == c].sum(axis=0)
        act = act / (act.max() + 1e-9)
        curve = act if kind == "act" else np.concatenate([[0], np.maximum(np.diff(act), 0)])
        out[c] = dr.peak_pick(curve, times, delta)
    return out, times[-1]


def one(args):
    row, track = args
    d, _ = dr.audio(row)
    g = guitarset.audio(track)
    n = min(len(d), len(g), 30 * 44100)
    d, g = d[:n], g[:n]
    truth = {c: t[t < n / 44100] for c, t in dr.hits(row).items()}
    g_level = g * np.sqrt((d ** 2).mean() / ((g ** 2).mean() + 1e-12))
    out = {}
    for name, split, free in CONFIGS:
        for mix, db in MIXES:
            x = d if db is None else d + g_level * 10 ** (-db / 20)
            hits, _ = hits_of(x, split, free)
            for c in PICK:
                out[(name, mix, c)] = dr.onset_f(hits[c], truth[c])[0]
        hits, seconds = hits_of(g, split, free)
        for c in PICK:
            out[(name, "guitar alone, false hits a second", c)] = len(hits[c]) / seconds
    return out


if __name__ == "__main__":
    rows = dr.pieces("test")[:48]
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][:48]
    with mp.Pool(12) as pool:
        res = pool.map(one, list(zip(rows, tracks)))
    for name, _, _ in CONFIGS:
        print(name)
        for mix in [m for m, _ in MIXES] + ["guitar alone, false hits a second"]:
            print(f"   {mix:36s}" + "  ".join(f"{c} {np.mean([r[(name, mix, c)] for r in res]):.2f}" for c in PICK))
