"""A bass line read per half beat from NNLS note activations (GuitarSet comp takes, true beats): the lowest note
sounding at the middle of each half beat is the reference, scored exactly and by pitch class. Compares the loudest
low note, the lowest note above a share of the loudest, a smooth path, and a prior toward the chord's root."""

import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import multiprocessing as mp

import numpy as np

import chordlab as cl
import guitarset
from features import FEATURES

NOTES = np.arange(40, 89)
CENTER = 4096 / 44100


def half_beats(beats):
    b = np.array([x["time"] for x in beats])
    mids = (b[:-1] + b[1:]) / 2
    edges = np.sort(np.concatenate([b, mids]))
    return edges


def window_activations(act, hop, edges):
    frames = np.clip(np.round((edges - CENTER) / hop).astype(int), 0, len(act) - 1)
    return np.stack([act[a:max(a + 1, c)].mean(0) for a, c in zip(frames[:-1], frames[1:])])


def reference(notes, times):
    out = []
    for t in times:
        sounding = [n["midi"] for n in notes if n["time"] <= t < n["time"] + n["duration"]]
        out.append(round(min(sounding)) if sounding else None)
    return out


def roots_at(chords, times):
    idx = cl.truth_at(chords, times)
    return [None if i is None or i < 0 else i // 2 for i in idx]


def viterbi_notes(w, top, jump):
    cand = np.arange(40, top + 1) - 40
    e = np.log(w[:, cand] / (w[:, cand].max(axis=1, keepdims=True) + 1e-12) + 1e-3)
    k = len(cand)
    cost = -jump * np.abs(np.arange(k)[:, None] - np.arange(k)[None, :])
    score = e[0].copy()
    back = np.zeros((len(e), k), int)
    for t in range(1, len(e)):
        m = score[:, None] + cost
        back[t] = m.argmax(0)
        score = m.max(0) + e[t]
    path = np.zeros(len(e), int)
    path[-1] = score.argmax()
    for t in range(len(e) - 1, 0, -1):
        path[t - 1] = back[t, path[t]]
    return cand[path] + 40


def methods(w, roots):
    out = {}
    out["loudest E2-D#3"] = 40 + w[:, :12].argmax(1)
    out["loudest E2-G3"] = 40 + w[:, :16].argmax(1)
    for share in (0.3, 0.5, 0.7):
        low = []
        for row in w[:, :25]:
            m = row.max()
            low.append(40 + int(np.flatnonzero(row >= share * m)[0]) if m > 0 else 40)
        out[f"lowest over {share}"] = np.array(low)
    for jump in (0.05, 0.2):
        out[f"path E2-G3 jump {jump}"] = viterbi_notes(w, 55, jump)
    if roots is not None:
        boosted = w[:, :16] / (w[:, :16].max(1, keepdims=True) + 1e-12)
        bonus = np.array([[0.5 if r is not None and (40 + j) % 12 == r else 0 for j in range(16)] for r in roots])
        out["loudest E2-G3 + true root"] = 40 + (boosted + bonus).argmax(1)
    return out


def one(item):
    track, label = item
    act = np.load(os.path.join(FEATURES, track + ".nnls.npz"))["notes_d0.8"]
    hop = float(np.load(os.path.join(FEATURES, track + ".nnls.npz"))["hop"])
    edges = half_beats(label["beats"])
    w = window_activations(act, hop, edges)
    mids = (edges[:-1] + edges[1:]) / 2
    ref = reference(label["notes"], mids)
    roots = roots_at(label["chords"], mids)
    out = {}
    for name, est in methods(w, roots).items():
        pairs = [(e, r) for e, r in zip(est, ref) if r is not None]
        out[name] = (np.mean([e == r for e, r in pairs]), np.mean([e % 12 == r % 12 for e, r in pairs]))
    out["reference range"] = (min(r for r in ref if r is not None), np.percentile([r for r in ref if r is not None], 90))
    return out


if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "comp"]
    with mp.Pool(12) as pool:
        res = pool.map(one, items)
    print(len(res), "comp takes; reference lowest note median low",
          np.median([r["reference range"][0] for r in res]), "90th pct", np.median([r["reference range"][1] for r in res]))
    for name in res[0]:
        if name == "reference range":
            continue
        print(f"{name:28s} exact {np.mean([r[name][0] for r in res]):.3f}  pitch class {np.mean([r[name][1] for r in res]):.3f}")
