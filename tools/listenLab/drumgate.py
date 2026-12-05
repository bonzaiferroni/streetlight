"""Whether a clip holds drums: the share of its band spectrum the fixed drum templates explain when 4 free components
are there to take whatever else sounds. Groove grooves alone, Groove under a GuitarSet comp take at equal level,
GuitarSet comp takes alone, and the capture."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import drums as dr
import field
import guitarset

T = np.load(os.path.join(dr.DATA, "..", "templates.npz"))
W, LABELS = T["w"], T["labels"]


def share(samples, rate=44100):
    times, hertz, mag = dr.spectrogram(samples, rate)
    v = (mag @ dr.band_matrix(hertz)).T
    h, free = dr.nmf_activations(v, W, free=4)
    drums = W @ h[: W.shape[1]]
    return float(drums.sum() / (v.sum() + 1e-12))


def groove(row):
    s, _ = dr.audio(row)
    return share(s[: 30 * 44100])


def guitar(track):
    return share(guitarset.audio(track)[: 30 * 44100])


def mixed(args):
    row, track = args
    d, _ = dr.audio(row)
    g = guitarset.audio(track)
    n = min(len(d), len(g), 30 * 44100)
    d, g = d[:n], g[:n]
    g = g * np.sqrt((d ** 2).mean() / ((g ** 2).mean() + 1e-12))
    return share(d + g)


if __name__ == "__main__":
    rows = dr.pieces("test")[:40]
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][:40]
    with mp.Pool(12) as pool:
        g = pool.map(groove, rows)
        a = pool.map(guitar, tracks)
        m = pool.map(mixed, list(zip(rows, tracks)))
    for name, x in (("drums alone", g), ("drums level with guitar", m), ("guitar alone", a)):
        x = np.array(x)
        print(f"{name:24s} share explained by drum templates: min {x.min():.2f}, 10th {np.percentile(x, 10):.2f}, median {np.median(x):.2f}, 90th {np.percentile(x, 90):.2f}, max {x.max():.2f}")
    print("capture", round(share(field.load("../../data/listen/captured/At The Bottom Of Everything listen 4.ogx")), 2))


def high(samples, rate=44100):
    """(share of energy above 6 kHz, how peaky that band's onsets are: the mean of its flux's top tenth over its median)."""
    times, hertz, mag = dr.spectrogram(samples, rate)
    e = mag ** 2
    hf = e[:, hertz >= 6000].sum(1)
    flux = np.maximum(np.diff(np.log1p(100 * mag[:, hertz >= 6000]), axis=0), 0).sum(1)
    top = np.sort(flux)[-max(1, len(flux) // 10):].mean()
    return float(hf.sum() / (e.sum() + 1e-12)), float(top / (np.median(flux) + 1e-9))


def high_groove(row):
    return high(dr.audio(row)[0][: 30 * 44100])


def high_guitar(track):
    return high(guitarset.audio(track)[: 30 * 44100])


def high_mixed(args):
    row, track = args
    d, _ = dr.audio(row)
    g = guitarset.audio(track)
    n = min(len(d), len(g), 30 * 44100)
    d, g = d[:n], g[:n]
    g = g * np.sqrt((d ** 2).mean() / ((g ** 2).mean() + 1e-12)) * 2
    return high(d + g)


def high_report():
    rows = dr.pieces("test")[:40]
    tracks = [t for t, l in guitarset.tracks() if l["style"] == "comp"][:40]
    with mp.Pool(12) as pool:
        out = {"drums alone": pool.map(high_groove, rows), "drums 6 dB under guitar": pool.map(high_mixed, list(zip(rows, tracks))),
               "guitar alone": pool.map(high_guitar, tracks)}
    for name, x in out.items():
        x = np.array(x)
        print(f"{name:24s} high share {np.percentile(x[:, 0], 10):.4f}–{np.percentile(x[:, 0], 90):.4f} (min {x[:, 0].min():.4f}); "
              f"high peakiness {np.percentile(x[:, 1], 10):.1f}–{np.percentile(x[:, 1], 90):.1f} (min {x[:, 1].min():.1f}, max {x[:, 1].max():.1f})")
    print("capture", high(field.load("../../data/listen/captured/At The Bottom Of Everything listen 4.ogx")))
