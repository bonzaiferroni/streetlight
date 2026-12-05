"""Drums on the Groove MIDI Dataset (Gillick et al. 2019, CC BY 4.0): drum-module audio with the played MIDI. Three
classes, kick, snare (with rim) and timekeeper (hi-hat and ride), each scored by onset F within 50 ms."""

import csv
import os

import mido
import numpy as np
import soundfile as sf

DATA = os.environ.get("GROOVE_DATA", os.path.join(os.path.dirname(__file__), "../../data/listen/groove/groove"))
CLASSES = {"kick": {35, 36}, "snare": {37, 38, 40}, "hat": {22, 26, 42, 44, 46, 51, 53, 59}}
FRAME, HOP, FFT = 2048, 441, 2048


def pieces(split=None, beat_type="beat"):
    with open(os.path.join(DATA, "info.csv")) as f:
        rows = [r for r in csv.DictReader(f) if r["beat_type"] == beat_type and r["audio_filename"]]
    return [r for r in rows if split is None or r["split"] == split]


def hits(row):
    """{class: onset seconds} from the MIDI."""
    out = {c: [] for c in CLASSES}
    t = 0.0
    for msg in mido.MidiFile(os.path.join(DATA, row["midi_filename"])):
        t += msg.time
        if msg.type == "note_on" and msg.velocity > 0:
            for c, notes in CLASSES.items():
                if msg.note in notes:
                    out[c].append(t)
    return {c: np.array(v) for c, v in out.items()}


def audio(row):
    samples, rate = sf.read(os.path.join(DATA, row["audio_filename"]), dtype="float32")
    if samples.ndim > 1:
        samples = samples.mean(axis=1)
    return samples, rate


def spectrogram(samples, rate):
    count = (len(samples) - FRAME) // HOP + 1
    index = np.arange(FRAME)[None, :] + HOP * np.arange(count)[:, None]
    mag = np.abs(np.fft.rfft(samples[index] * np.hanning(FRAME)[None, :], n=FFT, axis=1))
    times = (np.arange(count) * HOP + FRAME / 2) / rate
    hertz = np.arange(mag.shape[1]) * rate / FFT
    return times, hertz, mag


def peak_pick(curve, times, delta=1.0, spread=3, window=0.5, hop=HOP / 44100):
    """Times of local maxima above the running median plus delta times the curve's std."""
    from scipy.ndimage import median_filter
    base = median_filter(curve, size=max(3, int(window / hop)))
    level = base + delta * curve.std()
    out = []
    for i in range(1, len(curve) - 1):
        lo, hi = max(0, i - spread), min(len(curve), i + spread + 1)
        if curve[i] == curve[lo:hi].max() and curve[i] > level[i]:
            out.append(times[i])
    return np.array(out)


def onset_f(est, ref, window=0.05):
    if len(est) == 0 or len(ref) == 0:
        return (1.0, 1.0, 1.0) if len(est) == len(ref) else (0.0, 0.0, 0.0)
    used = np.zeros(len(est), bool)
    hits_ = 0
    for r in ref:
        d = np.abs(est - r)
        d[used] = np.inf
        i = int(np.argmin(d))
        if d[i] <= window:
            used[i] = True
            hits_ += 1
    p, rc = hits_ / len(est), hits_ / len(ref)
    return (0.0 if hits_ == 0 else 2 * p * rc / (p + rc)), p, rc


def band_matrix(hertz, bands=96, low=30.0, high=16000.0):
    """Triangular log-spaced bands folding a linear spectrum, as a (bins, bands) matrix."""
    edges = np.geomspace(low, high, bands + 2)
    m = np.zeros((len(hertz), bands))
    for i in range(bands):
        lo, mid, hi = edges[i: i + 3]
        m[:, i] = np.maximum(0, np.minimum((hertz - lo) / (mid - lo), (hi - hertz) / (hi - mid)))
    return m


def nmf_activations(v, w_fixed, free=4, iterations=60, seed=0):
    """KL NMF of v (bands, frames) with w_fixed's columns held and free columns learned: (activations of all
    columns, the learned free columns)."""
    rng = np.random.default_rng(seed)
    bands, frames = v.shape
    w = np.hstack([w_fixed, rng.random((bands, free)) + 0.1])
    h = rng.random((w.shape[1], frames)) + 0.1
    eps = 1e-9
    fixed = w_fixed.shape[1]
    for _ in range(iterations):
        wh = w @ h + eps
        h *= (w.T @ (v / wh)) / (w.sum(axis=0)[:, None] + eps)
        if free:
            wh = w @ h + eps
            w[:, fixed:] *= ((v / wh) @ h[fixed:].T) / (h[fixed:].sum(axis=1)[None, :] + eps)
            w[:, fixed:] /= w[:, fixed:].sum(axis=0, keepdims=True) + eps
    return h, w[:, fixed:]


def hits_with_velocity(row):
    """{class: (onset seconds, velocity)} from the MIDI."""
    out = {c: [] for c in CLASSES}
    t = 0.0
    for msg in mido.MidiFile(os.path.join(DATA, row["midi_filename"])):
        t += msg.time
        if msg.type == "note_on" and msg.velocity > 0:
            for c, notes in CLASSES.items():
                if msg.note in notes:
                    out[c].append((t, msg.velocity))
    return {c: np.array(v).reshape(-1, 2) for c, v in out.items()}
