"""Laplacian structural segmentation (McFee & Ellis 2014): a recurrence graph of beats whose stacked chroma repeats,
joined with a path graph of neighboring beats by timbre; the smallest eigenvectors of its normalized Laplacian, cut
into k clusters, give each beat a section label, and label changes give boundaries."""
import numpy as np
from scipy.cluster.vq import kmeans2
from scipy.ndimage import median_filter

import baseline as b


def stack(x, n=4):
    """Each row joined with the n - 1 rows before it (time-delay embedding), the first rows padded by repetition."""
    padded = np.vstack([np.repeat(x[:1], n - 1, axis=0), x])
    return np.hstack([padded[i: i + len(x)] for i in range(n)])


def recurrence(feat, k=None, width=3):
    """Mutual k-nearest-neighbor recurrence, excluding neighbors within width beats, diagonally median-filtered so
    repeated passages (paths) stand out."""
    x = b.unit_rows(stack(b.unit_rows(feat), 4))
    n = len(x)
    k = k or max(3, int(2 * np.ceil(np.sqrt(n))))
    sim = x @ x.T
    for d in range(-width, width + 1):
        idx = np.arange(max(0, -d), min(n, n - d))
        sim[idx, idx + d] = -np.inf
    nn = np.argsort(-sim, axis=1)[:, :k]
    r = np.zeros((n, n), bool)
    r[np.repeat(np.arange(n), k), nn.ravel()] = True
    r = r & r.T
    # filter along diagonals: convert to time-lag, median over time, back
    lag = np.zeros((n, n))
    for i in range(n):
        lag[i, :] = np.roll(r[i], -i)
    lag = median_filter(lag, size=(7, 1))
    out = np.zeros((n, n))
    for i in range(n):
        out[i] = np.roll(lag[i], i)
    return np.maximum(out, out.T)


def path(mfcc):
    x = (mfcc - mfcc.mean(axis=0)) / (mfcc.std(axis=0) + 1e-9)
    d = np.sum(np.diff(x, axis=0) ** 2, axis=1)
    sigma = np.median(d) or 1
    w = np.exp(-d / sigma)
    n = len(x)
    p = np.zeros((n, n))
    p[np.arange(n - 1), np.arange(1, n)] = w
    return p + p.T


def embed(feat, eigen=10):
    rec = recurrence(feat["chroma"])
    pth = path(feat["mfcc"])
    deg_r, deg_p = rec.sum(axis=1), pth.sum(axis=1)
    mu = deg_p.dot(deg_r + deg_p) / ((deg_r + deg_p) ** 2).sum()
    a = mu * rec + (1 - mu) * pth
    d = a.sum(axis=1)
    d[d == 0] = 1
    lap = np.eye(len(a)) - a / np.sqrt(np.outer(d, d))
    vals, vecs = np.linalg.eigh(lap)
    vecs = median_filter(vecs[:, :eigen], size=(9, 1))
    return vecs


def segment(vecs, k, seed=0):
    """(beat labels, boundary beat indices) for k sections."""
    x = vecs[:, :k]
    x = x / (np.linalg.norm(x, axis=1, keepdims=True) + 1e-9)
    rng = np.random.default_rng(seed)
    best = None
    for _ in range(5):
        cent, lab = kmeans2(x, k, minit="++", seed=rng)
        cost = ((x - cent[lab]) ** 2).sum()
        if best is None or cost < best[0]:
            best = (cost, lab)
    labels = best[1]
    bounds = list(np.flatnonzero(np.diff(labels)) + 1)
    return labels, bounds
