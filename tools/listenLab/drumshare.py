"""An absolute test for a drum hit: a peak counts only when the drum's template explains at least a share of the
frame's band spectrum there. Relative thresholds always find peaks, drums or none; this asks whether the drum is
loud. Configs as drumhpss.py; onset F in mixes and false hits a second on guitar alone, by share."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import drumhpss as dh
import drums as dr
import guitarset

SHARES = (0.0, 0.1, 0.2, 0.3, 0.4, 0.5)
CONFIGS = [("plain", False, 0), ("split", True, 0), ("split, free 4", True, 4)]


def hits_of(samples, split, free, rate=44100):
    times, hertz, mag = dr.spectrogram(samples, rate)
    if split:
        mag = dh.percussive(mag)
    v = (mag @ dr.band_matrix(hertz)).T
    h, _ = dr.nmf_activations(v, dh.W, free=free)
    total = v.sum(axis=0) + 1e-12
    out = {}
    for c, (kind, delta) in dh.PICK.items():
        cols = np.flatnonzero(dh.LABELS == c)
        share = (dh.W[:, cols] @ h[cols]).sum(axis=0) / total
        act = h[cols].sum(axis=0)
        act = act / (act.max() + 1e-9)
        curve = act if kind == "act" else np.concatenate([[0], np.maximum(np.diff(act), 0)])
        peaks = dr.peak_pick(curve, times, delta)
        idx = np.clip(np.searchsorted(times, peaks), 0, len(times) - 1)
        # the share at the peak or just after it, where the hit's body sits
        near = np.maximum(share[idx], share[np.minimum(idx + 2, len(share) - 1)])
        for s in SHARES:
            out[(c, s)] = peaks[near >= s]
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
        for mix, db in dh.MIXES:
            x = d if db is None else d + g_level * 10 ** (-db / 20)
            hits, _ = hits_of(x, split, free)
            for (c, s), found in hits.items():
                out[(name, mix, c, s)] = dr.onset_f(found, truth[c])[0]
        hits, seconds = hits_of(g, split, free)
        for (c, s), found in hits.items():
            out[(name, "guitar alone", c, s)] = len(found) / seconds
    return out


if __name__ == "__main__":
    rows = dr.pieces("test")[:48]
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][:48]
    with mp.Pool(12) as pool:
        res = pool.map(one, list(zip(rows, tracks)))
    for name, _, _ in CONFIGS:
        print(name)
        for s in SHARES:
            cells = []
            for mix in [m for m, _ in dh.MIXES] + ["guitar alone"]:
                cells.append(mix.replace("drums ", "").replace(" with guitar", "").replace(" under guitar", " under")[:12] + " "
                             + "/".join(f"{np.mean([r[(name, mix, c, s)] for r in res]):.2f}" for c in dh.PICK))
            print(f"   share {s:.1f}: " + " | ".join(cells))
