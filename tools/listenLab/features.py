"""Computes each track's chroma vectors and onset curves under several front ends and caches them as .npz, so the
back ends (profiles, priors, temperatures) are swept offline in seconds."""

import multiprocessing as mp
import os
import sys

import numpy as np

import baseline as b
import guitarset

FEATURES = os.path.join(guitarset.DATA, "features")


class Spectra:
    """Magnitude spectra of frames of [size] samples, [hop] apart, windowed by [window], zero-padded to [fft]."""

    def __init__(self, samples, rate, size, hop, fft, window, min_hz=b.MIN_CHROMA_HERTZ, max_hz=b.MAX_CHROMA_HERTZ):
        self.rate, self.hop_seconds = rate, hop / rate
        count = (len(samples) - size) // hop + 1
        index = np.arange(size)[None, :] + hop * np.arange(count)[:, None]
        frames = samples[index].astype(np.float64)
        self.rms = np.sqrt((frames ** 2).mean(axis=1))
        if window == "hann":
            frames = frames * np.hanning(size)[None, :]
        self.mag = np.abs(np.fft.rfft(frames, n=fft, axis=1))[:, : fft // 2]
        hertz = np.arange(fft // 2) * rate / fft
        with np.errstate(divide="ignore"):
            semitone = 69 + 12 * np.log2(hertz / 440)
        semitone[(hertz < min_hz) | (hertz > max_hz)] = np.nan
        self.semitone = semitone
        self.matrix = b.chroma_matrix(semitone)


def weighted_chroma(spectra, mag, weight):
    per_frame = b.unit_rows(mag @ spectra.matrix)
    return b.unit_rows((per_frame * weight[:, None]).sum(axis=0))


def compute(track_label):
    track, label = track_label
    out_path = os.path.join(FEATURES, track + ".npz")
    if os.path.exists(out_path):
        return track
    samples = guitarset.audio(track)
    rate = label["rate"]
    out = {}

    rect = Spectra(samples, rate, 2048, 480, 4096, "rect")
    out["hop"] = rect.hop_seconds
    for share in (0.0, 0.4, 0.8, 1.2):
        out[f"chroma_rect_s{share}"] = weighted_chroma(rect, b.fundamentals_of(rect.mag, 5, share), rect.rms)
    out["chroma_rect_s0.8_flat"] = weighted_chroma(rect, b.fundamentals_of(rect.mag, 5, 0.8), np.ones_like(rect.rms))
    out["flux_rect"] = np.concatenate([[0.0], np.maximum(np.diff(rect.mag, axis=0), 0).sum(axis=1)])
    del rect

    hann = Spectra(samples, rate, 2048, 480, 4096, "hann")
    for share in (0.0, 0.8):
        out[f"chroma_hann_s{share}"] = weighted_chroma(hann, b.fundamentals_of(hann.mag, 5, share), hann.rms)
    log_mag = np.log1p(100 * hann.mag)
    out["chroma_hann_log"] = weighted_chroma(hann, log_mag, hann.rms)
    out["flux_hann"] = np.concatenate([[0.0], np.maximum(np.diff(hann.mag, axis=0), 0).sum(axis=1)])
    out["flux_hann_log"] = np.concatenate([[0.0], np.maximum(np.diff(log_mag, axis=0), 0).sum(axis=1)])
    del hann, log_mag

    # a long frame resolves the low strings into semitones: 16384 at 44.1k is 2.7 Hz a bin
    long = Spectra(samples, rate, 16384, 4096, 16384, "hann", min_hz=55.0)
    for share in (0.0, 0.8):
        out[f"chroma_long_s{share}"] = weighted_chroma(long, b.fundamentals_of(long.mag, 5, share), long.rms)
    out["chroma_long_log"] = weighted_chroma(long, np.log1p(100 * long.mag), long.rms)
    long_bass = Spectra(samples, rate, 16384, 4096, 16384, "hann", min_hz=55.0, max_hz=262.0)
    out["chroma_long_bass"] = weighted_chroma(long_bass, long_bass.mag, long_bass.rms)
    np.savez(out_path, **out)
    return track


def build(workers=8):
    os.makedirs(FEATURES, exist_ok=True)
    items = list(guitarset.tracks())
    with mp.Pool(workers) as pool:
        for i, _ in enumerate(pool.imap_unordered(compute, items)):
            if i % 40 == 0:
                print(i, file=sys.stderr, flush=True)


def load():
    """(track, label, features) for each track."""
    for track, label in guitarset.tracks():
        yield track, label, dict(np.load(os.path.join(FEATURES, track + ".npz")))


if __name__ == "__main__":
    build()
