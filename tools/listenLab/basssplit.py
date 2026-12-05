"""Splitting the bass line at re-plucks: the half-beat bass path merges each run on one pitch into one note, so a line
repeating a note reads as one long note. GuitarSet comp takes on true beats; the reference is each note on the two
lowest strings below G#3. Note F with onsets within 100 ms (the line is placed on half beats) and the pitch class
matched. Compares no split, a split where the note's activation rises between half beats, and a split at onsets of
the spectrum below 300 Hz."""

import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import multiprocessing as mp

import numpy as np

import bassline as B
import features
import guitarset
import songsim as ss
from features import FEATURES

RISES = (1.2, 1.5, 2.0)


def path(w, roots, jump=0.05, bonus=1.0):
    k = 16
    e = np.log(w[:, :k] / (w[:, :k].max(1, keepdims=True) + 1e-12) + 1e-3)
    e = e + np.array([[bonus if r is not None and (40 + j) % 12 == r else 0 for j in range(k)] for r in roots])
    cost = -jump * np.abs(np.arange(k)[:, None] - np.arange(k)[None, :])
    score = e[0].copy()
    back = np.zeros((len(e), k), int)
    for t in range(1, len(e)):
        m = score[:, None] + cost
        back[t] = m.argmax(0)
        score = m.max(0) + e[t]
    p = np.zeros(len(e), int)
    p[-1] = score.argmax()
    for t in range(len(e) - 1, 0, -1):
        p[t - 1] = back[t, p[t]]
    return 40 + p


def notes_of(est, edges, splits):
    """(start seconds, midi) of each note: runs of one pitch, broken at each half beat in splits."""
    out = []
    for h, m in enumerate(est):
        if h == 0 or m != est[h - 1] or h in splits:
            out.append((edges[h], int(m)))
    return out


def low_onsets(samples, rate=44100, delta=1.5):
    s = features.Spectra(samples, rate, 2048, 441, 4096, "hann", min_hz=20, max_hz=20000)
    hertz = np.arange(s.mag.shape[1]) * rate / 4096
    low = np.log1p(100 * s.mag[:, hertz < 300])
    flux = np.concatenate([[0.0], np.maximum(np.diff(low, axis=0), 0).sum(1)])
    env = flux - np.convolve(flux, np.ones(50) / 50, mode="same")
    times = np.arange(len(flux)) * s.hop_seconds + 1024 / rate
    peaks = [i for i in range(1, len(env) - 1) if env[i] > env[i - 1] and env[i] >= env[i + 1] and env[i] > delta * env.std()]
    return times[peaks]


def score(est_notes, ref):
    used = [False] * len(est_notes)
    hits = 0
    for t, m in ref:
        for i, (et, em) in enumerate(est_notes):
            if not used[i] and abs(et - t) <= 0.1 and em % 12 == m % 12:
                used[i] = True
                hits += 1
                break
    if not hits:
        return 0.0
    p, r = hits / len(est_notes), hits / len(ref)
    return 2 * p * r / (p + r)


def one(item):
    track, label = item
    d = np.load(os.path.join(FEATURES, track + ".nnls.npz"))
    act, hop = d["notes_d0.8"], float(d["hop"])
    beats = np.array([x["time"] for x in label["beats"]])
    edges = B.half_beats(label["beats"])
    w = B.window_activations(act, hop, edges)
    samples = guitarset.audio(track)
    f = ss.analyze(samples, 44100, true_beats=beats)
    chords = ss.chart(f, [], ["A"], pool=False)
    mids = (edges[:-1] + edges[1:]) / 2
    roots = [int(chords[i]) // 2 for i in np.clip(np.searchsorted(beats, mids, side="right") - 1, 0, len(chords) - 1)]
    est = path(w, roots)
    ref = [(n["time"], round(n["midi"])) for n in label["notes"] if n["string"] <= 1 and n["midi"] < 56]
    if not ref:
        return None
    out = {"no split": score(notes_of(est, edges, set()), ref)}
    for rise in RISES:
        splits = {h for h in range(1, len(est)) if est[h] == est[h - 1]
                  and w[h, est[h] - 40] > rise * w[h - 1, est[h] - 40]}
        out[f"activation rise {rise}"] = score(notes_of(est, edges, splits), ref)
    for delta in (1.0, 1.5, 2.0):
        onsets = low_onsets(samples, delta=delta)
        for reach in (0.05, 0.07, 0.1):
            cut = {h for h in range(1, len(est)) if np.any(np.abs(onsets - edges[h]) <= reach)}
            out[f"low onset {delta} sd, {reach} s"] = score(notes_of(est, edges, cut), ref)
            if (delta, reach) == (1.5, 0.07):
                splits = cut
    out["reference notes"] = len(ref)
    out["estimated, no split"] = len(notes_of(est, edges, set()))
    out["estimated, onset"] = len(notes_of(est, edges, splits))
    return out


if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "comp"]
    with mp.Pool(12) as pool:
        res = [r for r in pool.map(one, items) if r]
    print(len(res), "comp takes with bass-string notes")
    for k in res[0]:
        print(f"{k:24s} {np.mean([r[k] for r in res]):.3f}")
