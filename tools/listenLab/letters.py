"""How many letters: k-means of segment embeddings at k = 3 always gives three letters, so a song of three segments
(A B A) comes out A B C. Sweeps a merge of clusters whose centers lie within a distance, on SALAMI pairwise label F
(annotator 1, large scale) at Foote + structural boundaries, against the plain k = 3."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import laplacian as lp
import salami
import segment as sg

CACHE = os.path.join(os.path.dirname(__file__), "../../data/listen/salami/features")
THRESHOLDS = [0.0, 0.2, 0.3, 0.4, 0.5, 0.6, 0.8]


def boundaries(f):
    z = lambda x: (x - x.mean()) / (x.std() + 1e-9)
    nov = z(sg.novelty(sg.ssm(f, 8, 0.5), 32)) + z(sg.structural_novelty(lp.recurrence(f["chroma"]), 8))
    return [p for p in sg.peaks(nov, 16) if p > 0]


def kmeans(means, k):
    """Deterministic k-means as the Kotlin port: farthest-first from the first point, Lloyd to rest."""
    cent = [means[0]]
    while len(cent) < k:
        cent.append(max(means, key=lambda p: min(((c - p) ** 2).sum() for c in cent)))
    cent = [c.copy() for c in cent]
    groups = [-1] * len(means)
    for _ in range(100):
        nxt = [int(np.argmin([((c - p) ** 2).sum() for c in cent])) for p in means]
        if nxt == groups:
            break
        groups = nxt
        for g in range(k):
            m = [p for p, gg in zip(means, groups) if gg == g]
            if m:
                cent[g] = np.mean(m, axis=0)
    return groups, cent


def merged(groups, cent, threshold):
    """Clusters joined while the two nearest centers lie within threshold."""
    groups = list(groups)
    cent = {g: c for g, c in enumerate(cent) if g in groups}
    while len(cent) > 1:
        keys = list(cent)
        pairs = [(np.sqrt(((cent[a] - cent[b]) ** 2).sum()), a, b) for i, a in enumerate(keys) for b in keys[i + 1:]]
        d, a, b = min(pairs)
        if d >= threshold:
            break
        groups = [a if g == b else g for g in groups]
        cent[a] = (cent[a] + cent[b]) / 2
        del cent[b]
    return groups


def letters(f, threshold, k=3):
    n = len(f["beats"])
    bounds = boundaries(f)
    vecs = lp.embed(f)[:, :k]
    vecs = vecs / (np.linalg.norm(vecs, axis=1, keepdims=True) + 1e-9)
    edges = [0] + bounds + [n]
    means = [vecs[a:e].mean(0) for a, e in zip(edges[:-1], edges[1:])]
    groups, cent = kmeans(means, min(k, len(means)))
    return edges, merged(groups, cent, threshold)


def one(song):
    f = dict(np.load(os.path.join(CACHE, song + ".npz")))
    ref = salami.uppercase(song)
    if ref is None or len(f["beats"]) < 64:
        return None
    times = np.arange(0, float(f["duration"]), 0.5)
    ref_starts = np.array([t for t, _ in ref])
    ref_labels = sg.labels_at(times, ref_starts, [label for _, label in ref])
    out = {}
    for th in THRESHOLDS:
        edges, groups = letters(f, th)
        est = sg.labels_at(times, np.array([f["beats"][e] for e in edges[:-1]]), groups)
        out[th] = sg.pairwise_f(est, ref_labels)
        out[(th, "letters")] = len(set(groups))
    return out


if __name__ == "__main__":
    songs = [s[:-4] for s in sorted(os.listdir(CACHE))]
    with mp.Pool(12) as pool:
        res = [r for r in pool.map(one, songs) if r]
    print(len(res), "songs")
    for th in THRESHOLDS:
        print(f"merge within {th}: pairwise F {np.mean([r[th] for r in res]):.3f}, "
              f"letters {np.mean([r[(th, 'letters')] for r in res]):.2f}")
