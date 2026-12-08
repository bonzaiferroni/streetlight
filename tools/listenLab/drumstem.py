"""Drums read from Spleeter's drum stem (`spleeter.py`, the 4-stem model) against the mix, on Groove test pieces alone
and under GuitarSet comp takes (`drumstrum.py`'s setup): the studio's NMF with strum templates and the share test on
each, and plain templates on the stem.

    python drumstem.py
"""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import drumhpss as dh
import drums as dr
import drumstrum as ds
import guitarset
import spleeter as sp

STRUMS = np.load(ds.CACHE)["w4"]
SHIPPED = {"kick": 0.1, "snare": 0.2, "hat": 0.2}
CONFIGS = [("mix, shipped", False, STRUMS, SHIPPED),
           ("stem, shipped", True, STRUMS, SHIPPED),
           ("stem, plain", True, None, {})]


def one(args):
    row, track = args
    d, _ = dr.audio(row)
    g = guitarset.audio(track)
    n = min(len(d), len(g), 30 * 44100)
    d, g = d[:n], g[:n]
    truth = {c: t[t < n / 44100] for c, t in dr.hits(row).items()}
    g_level = g * np.sqrt((d ** 2).mean() / ((g ** 2).mean() + 1e-12))
    out = {}
    inputs = [(mix, d if db is None else d + g_level * 10 ** (-db / 20)) for mix, db in dh.MIXES]
    inputs.append(("guitar alone", g))
    for mix, x in inputs:
        stem = sp.separated(np.asarray(x, np.float32), four=True)["drums"]
        for name, on_stem, strums, shares in CONFIGS:
            hits, seconds = ds.hits_of(stem if on_stem else x, False, strums, shares)
            for c in dh.PICK:
                out[(name, mix, c)] = (len(hits[c]) / seconds if mix == "guitar alone"
                                       else dr.onset_f(hits[c], truth[c])[0])
    return out


if __name__ == "__main__":
    rows = dr.pieces("test")[:48]
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][:48]
    with mp.Pool(10) as pool:
        res = pool.map(one, list(zip(rows, tracks)))
    for name, *_ in CONFIGS:
        cells = []
        for mix in [m for m, _ in dh.MIXES] + ["guitar alone"]:
            cells.append(mix.replace("drums ", "").replace(" with guitar", "").replace(" under guitar", " under")[:12]
                         + " " + "/".join(f"{np.mean([r[(name, mix, c)] for r in res]):.2f}" for c in dh.PICK))
        print(f"{name:16s} " + " | ".join(cells), flush=True)
