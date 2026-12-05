"""Fixed strum templates beside the drum templates: band spectra at the onsets of GuitarSet comp takes (takes 60 and
on, apart from the 48 mixed in the test), k-means into a few templates, held fixed in the NMF so a guitar's strums
have somewhere to go but the snare. With and without the percussive split, and the share test for kick and hi-hat."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np
from scipy.cluster.vq import kmeans2

import drumhpss as dh
import drums as dr
import guitarset

CACHE = os.path.join(dr.DATA, "..", "strum_templates.npz")


def strum_spectra(track):
    samples = guitarset.audio(track)
    times, hertz, mag = dr.spectrogram(samples, 44100)
    bands = mag @ dr.band_matrix(hertz)
    flux = np.concatenate([[0], np.maximum(np.diff(np.log1p(100 * mag), axis=0), 0).sum(1)])
    peaks = [i for i in range(1, len(flux) - 4) if flux[i] > flux[i - 1] and flux[i] >= flux[i + 1] and flux[i] > flux.mean() + flux.std()]
    return [bands[i:i + 4].mean(0) for i in peaks]


def learn(k):
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][60:]
    with mp.Pool(12) as pool:
        x = np.array([s for part in pool.map(strum_spectra, tracks) for s in part])
    x = x / (x.sum(1, keepdims=True) + 1e-9)
    cent, _ = kmeans2(x, k, minit="++", seed=0)
    w = cent.T
    return w / w.sum(0, keepdims=True), len(x)


def hits_of(samples, split, strums, shares, rate=44100):
    times, hertz, mag = dr.spectrogram(samples, rate)
    if split:
        mag = dh.percussive(mag)
    v = (mag @ dr.band_matrix(hertz)).T
    w = dh.W if strums is None else np.hstack([dh.W, strums])
    h, _ = dr.nmf_activations(v, w, free=0)
    total = v.sum(0) + 1e-12
    out = {}
    for c, (kind, delta) in dh.PICK.items():
        cols = np.flatnonzero(dh.LABELS == c)
        share = (dh.W[:, cols] @ h[cols]).sum(0) / total
        act = h[cols].sum(0)
        act = act / (act.max() + 1e-9)
        curve = act if kind == "act" else np.concatenate([[0], np.maximum(np.diff(act), 0)])
        peaks = dr.peak_pick(curve, times, delta)
        idx = np.clip(np.searchsorted(times, peaks), 0, len(times) - 1)
        near = np.maximum(share[idx], share[np.minimum(idx + 2, len(share) - 1)])
        out[c] = peaks[near >= shares.get(c, 0.0)]
    return out, times[-1]


CONFIGS = None


def one(args):
    row, track = args
    d, _ = dr.audio(row)
    g = guitarset.audio(track)
    n = min(len(d), len(g), 30 * 44100)
    d, g = d[:n], g[:n]
    truth = {c: t[t < n / 44100] for c, t in dr.hits(row).items()}
    g_level = g * np.sqrt((d ** 2).mean() / ((g ** 2).mean() + 1e-12))
    out = {}
    for name, split, strums, shares in CONFIGS:
        for mix, db in dh.MIXES:
            x = d if db is None else d + g_level * 10 ** (-db / 20)
            hits, _ = hits_of(x, split, strums, shares)
            for c in dh.PICK:
                out[(name, mix, c)] = dr.onset_f(hits[c], truth[c])[0]
        hits, seconds = hits_of(g, split, strums, shares)
        for c in dh.PICK:
            out[(name, "guitar alone", c)] = len(hits[c]) / seconds
    return out


if __name__ == "__main__":
    strums = {}
    for k in (2, 4):
        strums[k], count = learn(k)
        print(f"{k} strum templates from {count} onsets")
    np.savez(CACHE, w2=strums[2], w4=strums[4])
    CONFIGS = [("plain", False, None, {}), ("split", True, None, {}),
               ("strums 2", False, strums[2], {}), ("strums 4", False, strums[4], {}),
               ("split, strums 4", True, strums[4], {}),
               ("split, strums 4, share .2 kick/hat", True, strums[4], {"kick": 0.2, "hat": 0.2})]
    rows = dr.pieces("test")[:48]
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][:48]
    with mp.Pool(12) as pool:
        res = pool.map(one, list(zip(rows, tracks)))
    for name, *_ in CONFIGS:
        cells = []
        for mix in [m for m, _ in dh.MIXES] + ["guitar alone"]:
            cells.append(mix.replace("drums ", "").replace(" with guitar", "").replace(" under guitar", " under")[:12] + " "
                         + "/".join(f"{np.mean([r[(name, mix, c)] for r in res]):.2f}" for c in dh.PICK))
        print(f"{name:36s} " + " | ".join(cells))
