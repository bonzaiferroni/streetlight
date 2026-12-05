"""NNLS chroma (Mauch & Dixon 2010): a log-frequency spectrum, whitened, explained as a non-negative sum of note
templates whose harmonics decay geometrically; the note activations fold into pitch classes."""

import multiprocessing as mp
import os
import sys

import numpy as np
from scipy.optimize import nnls

import guitarset
from features import Spectra, FEATURES

BINS_PER_SEMITONE = 3
LOW_MIDI, HIGH_MIDI = 33, 108  # A1 .. C8 for the spectrum
NOTE_LOW, NOTE_HIGH = 40, 88  # guitar range E2 .. E6 for the templates
HARMONICS = 20


def log_axis():
    midi = np.arange(LOW_MIDI * BINS_PER_SEMITONE, HIGH_MIDI * BINS_PER_SEMITONE + 1) / BINS_PER_SEMITONE
    return midi, 440 * 2 ** ((midi - 69) / 12)


def log_spectrum(mag, rate, fft):
    """Each frame's magnitude interpolated onto the log-frequency axis."""
    _, hertz = log_axis()
    linear = np.arange(mag.shape[1]) * rate / fft
    return np.stack([np.interp(hertz, linear, row) for row in mag])


def whiten(log_spec, width_semitones=12):
    """Subtracts each bin's running mean over an octave and divides by the running std, flooring at 0."""
    w = width_semitones * BINS_PER_SEMITONE
    kernel = np.ones(w) / w
    out = np.empty_like(log_spec)
    for i, row in enumerate(log_spec):
        mean = np.convolve(row, kernel, mode="same")
        std = np.sqrt(np.maximum(np.convolve((row - mean) ** 2, kernel, mode="same"), 1e-12))
        out[i] = np.maximum(0, (row - mean) / std)
    return out


def dictionary(decay):
    midi, _ = log_axis()
    notes = np.arange(NOTE_LOW, NOTE_HIGH + 1)
    d = np.zeros((len(midi), len(notes)))
    for j, note in enumerate(notes):
        for h in range(1, HARMONICS + 1):
            position = note + 12 * np.log2(h)
            if position > HIGH_MIDI:
                break
            # a narrow triangle over neighbouring third-semitone bins
            distance = np.abs(midi - position) * BINS_PER_SEMITONE
            d[:, j] += np.maximum(0, 1 - distance) * decay ** (h - 1)
    return notes, d


def nnls_notes(white, decay=0.7):
    notes, d = dictionary(decay)
    return notes, np.stack([nnls(d, row, maxiter=200)[0] for row in white])


def fold(notes, activations, weight=None):
    weight = np.ones(len(activations)) if weight is None else weight
    chroma = np.zeros(12)
    per_note = (activations * weight[:, None]).sum(axis=0)
    for n, a in zip(notes, per_note):
        chroma[n % 12] += a
    return chroma / (np.linalg.norm(chroma) or 1)


def compute(track_label):
    track, label = track_label
    path = os.path.join(FEATURES, track + ".nnls.npz")
    if os.path.exists(path):
        return
    samples = guitarset.audio(track)
    s = Spectra(samples, label["rate"], 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    log_spec = log_spectrum(s.mag, s.rate, 16384)
    white = whiten(log_spec)
    out = {}
    for decay in (0.6, 0.8):
        notes, act = nnls_notes(white, decay)
        out[f"notes_d{decay}"] = act.astype(np.float32)
        out[f"chroma_nnls_d{decay}"] = fold(notes, act)
    out["chroma_white"] = fold(np.round(log_axis()[0]).astype(int), white)
    out["rms"] = s.rms
    out["hop"] = s.hop_seconds
    np.savez(path, **out)


if __name__ == "__main__":
    items = list(guitarset.tracks())
    with mp.Pool(16) as pool:
        for i, _ in enumerate(pool.imap_unordered(compute, items)):
            if i % 60 == 0:
                print(i, file=sys.stderr, flush=True)
