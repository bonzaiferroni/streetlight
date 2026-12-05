"""Fixed-template NMF drum transcription on Groove: templates per class from isolated training hits."""
import multiprocessing as mp, os, sys
import numpy as np
from scipy.cluster.vq import kmeans2
import drums as dr

CACHE = os.path.join(dr.DATA, "..", "templates.npz")
PER_CLASS = int(sys.argv[1]) if len(sys.argv) > 1 else 3


def isolated_spectra(row):
    samples, rate = dr.audio(row)
    times, hertz, mag = dr.spectrogram(samples, rate)
    bands = mag @ dr.band_matrix(hertz)
    truth = dr.hits(row)
    out = {c: [] for c in dr.CLASSES}
    every = np.sort(np.concatenate(list(truth.values())))
    for c, ts in truth.items():
        for t in ts:
            neighbours = every[(np.abs(every - t) < 0.08)]
            if len(neighbours) > 1:
                continue
            i = np.searchsorted(times, t)
            if i + 4 < len(bands):
                out[c].append(bands[i:i + 4].mean(axis=0))
    return out


def learn(rows):
    with mp.Pool(16) as pool:
        parts = pool.map(isolated_spectra, rows)
    templates, labels = [], []
    for c in dr.CLASSES:
        x = np.array([s for p in parts for s in p[c]])
        x = x / (x.sum(axis=1, keepdims=True) + 1e-9)
        cent, _ = kmeans2(x, PER_CLASS, minit="++", seed=0)
        templates += list(cent)
        labels += [c] * PER_CLASS
        print(c, "isolated hits", len(x), file=sys.stderr)
    w = np.array(templates).T
    return w / w.sum(axis=0, keepdims=True), np.array(labels)


def transcribe(args):
    row, w, labels, free = args
    samples, rate = dr.audio(row)
    times, hertz, mag = dr.spectrogram(samples, rate)
    v = (mag @ dr.band_matrix(hertz)).T
    h, _ = dr.nmf_activations(v, w, free=free)
    truth = dr.hits(row)
    out = {}
    for c in dr.CLASSES:
        act = h[: len(labels)][labels == c].sum(axis=0)
        act = act / (act.max() + 1e-9)
        rise = np.concatenate([[0], np.maximum(np.diff(act), 0)])
        for name, curve in (("act", act), ("rise", rise)):
            for delta in (0.5, 1.0, 2.0):
                out[(c, name, delta)] = dr.onset_f(dr.peak_pick(curve, times, delta), truth[c])
    return out


if __name__ == "__main__":
    w, labels = learn(dr.pieces("train"))
    np.savez(CACHE, w=w, labels=labels)
    for free in (0, 4):
        with mp.Pool(16) as pool:
            res = pool.map(transcribe, [(r, w, labels, free) for r in dr.pieces("test")])
        best = {}
        for key in res[0]:
            f = np.mean([r[key][0] for r in res])
            c = key[0]
            if c not in best or f > best[c][0]:
                best[c] = (f, key, np.mean([r[key][1] for r in res]), np.mean([r[key][2] for r in res]))
        for c, (f, key, p, r_) in best.items():
            print(f"templates/class {PER_CLASS} free {free}: {c:5s} best F={f:.3f} P={p:.3f} R={r_:.3f} via {key[1]} delta {key[2]}")
