"""Boundaries and labels from beat-synchronous features, and their scores against SALAMI annotations."""

import os

import numpy as np
from scipy.ndimage import median_filter
from scipy.cluster.hierarchy import fcluster, linkage

import baseline as b
import salami
import sections


def load():
    out = []
    for f in sorted(os.listdir(sections.CACHE)):
        song = f[:-4]
        ref1, ref2 = salami.uppercase(song, 1), salami.uppercase(song, 2)
        if ref1 is None:
            continue
        out.append((song, dict(np.load(os.path.join(sections.CACHE, f))), ref1, ref2))
    return out


def standardize(x):
    return (x - x.mean(axis=0)) / (x.std(axis=0) + 1e-9)


def ssm(feat, smooth=8, chroma_weight=0.5):
    """Self-similarity over beats of chroma and timbre, each median-smoothed over smooth beats, as cosine in [0, 1]."""
    c = b.unit_rows(median_filter(feat["chroma"], size=(smooth, 1)) if smooth > 1 else feat["chroma"])
    m = b.unit_rows(standardize(median_filter(feat["mfcc"], size=(smooth, 1)) if smooth > 1 else feat["mfcc"]))
    return chroma_weight * (c @ c.T) + (1 - chroma_weight) * (m @ m.T + 1) / 2


def novelty(s, half=16):
    """Foote novelty: a Gaussian-tapered checkerboard kernel correlated along the diagonal."""
    k = np.arange(-half, half) + 0.5
    taper = np.exp(-0.5 * (k / (half / 2)) ** 2)
    kernel = np.outer(taper, taper) * np.sign(np.outer(k, k))
    n = len(s)
    padded = np.pad(s, half, mode="edge")
    return np.array([(padded[i: i + 2 * half, i: i + 2 * half] * kernel).sum() for i in range(n)])


def peaks(curve, spread=8, delta=0.0):
    """Indices of local maxima within ±spread above mean + delta·std."""
    threshold = curve.mean() + delta * curve.std()
    out = []
    for i in range(len(curve)):
        lo, hi = max(0, i - spread), min(len(curve), i + spread + 1)
        if curve[i] == curve[lo:hi].max() and curve[i] > threshold:
            out.append(i)
    return out


def ref_boundaries(ref, duration):
    """Section starts strictly inside the music: no 0, no End, no silence edges."""
    starts = [t for t, label in ref if label.lower() not in ("end",)]
    return np.array([t for t in starts if 1.0 < t < duration - 1.0])


def hit_f(est, ref, window):
    if len(est) == 0 or len(ref) == 0:
        return 0.0, 0.0, 0.0
    used = np.zeros(len(est), bool)
    hits = 0
    for r in ref:
        d = np.abs(est - r)
        d[used] = np.inf
        i = int(np.argmin(d))
        if d[i] <= window:
            used[i] = True
            hits += 1
    p, r_ = hits / len(est), hits / len(ref)
    return (0.0 if hits == 0 else 2 * p * r_ / (p + r_)), p, r_


def labels_at(times, starts, names):
    idx = np.searchsorted(starts, times, side="right") - 1
    return [names[max(0, i)] for i in idx]


def pairwise_f(est_labels, ref_labels):
    """Pairwise frame clustering F (Levy & Sandler): pairs of frames sharing a label in both."""
    e = np.array(est_labels)
    r = np.array(ref_labels)
    same_e = e[:, None] == e[None, :]
    same_r = r[:, None] == r[None, :]
    iu = np.triu_indices(len(e), 1)
    se, sr = same_e[iu], same_r[iu]
    both = (se & sr).sum()
    if both == 0:
        return 0.0
    p, rc = both / se.sum(), both / sr.sum()
    return 2 * p * rc / (p + rc)


def cluster_segments(feat, bounds, threshold=0.5):
    """A letter for each segment between boundary beats, segments joined when their mean features are close."""
    edges = [0] + list(bounds) + [len(feat["chroma"])]
    c = b.unit_rows(feat["chroma"])
    m = standardize(feat["mfcc"])
    means = []
    for a, z in zip(edges[:-1], edges[1:]):
        if z <= a:
            z = a + 1
        means.append(np.concatenate([b.unit_rows(c[a:z].mean(axis=0)), 0.3 * m[a:z].mean(axis=0)]))
    means = np.array(means)
    if len(means) < 2:
        return ["A"] * len(means)
    groups = fcluster(linkage(means, "average", metric="cosine"), threshold, "distance")
    order = {}
    return [order.setdefault(g, chr(65 + len(order) % 26)) for g in groups]


def refine(coarse_peaks, fine_curve, reach=4):
    """Each coarse boundary moved to the strongest fine novelty within reach beats."""
    out = []
    for p in coarse_peaks:
        lo, hi = max(0, p - reach), min(len(fine_curve), p + reach + 1)
        out.append(lo + int(np.argmax(fine_curve[lo:hi])))
    return sorted(set(out))


def structural_novelty(recurrence, sigma=8):
    """Serrà et al. 2014: the recurrence matrix in time-lag form, smoothed, its rows differenced: a change in what
    repeats marks a boundary."""
    from scipy.ndimage import gaussian_filter
    n = len(recurrence)
    lag = np.stack([np.roll(recurrence[i], -i) for i in range(n)])
    lag = gaussian_filter(lag, sigma=(sigma, 0.5))
    nov = np.concatenate([[0.0], np.sqrt(((lag[1:] - lag[:-1]) ** 2).sum(axis=1))])
    return nov
