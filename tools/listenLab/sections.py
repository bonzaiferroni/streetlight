"""Sections by self-similarity over SALAMI: beat-synchronous chroma and timbre, a self-similarity matrix, novelty
boundaries (Foote 2000), and segment labels by clustering. Scored against annotator 1, with annotator 2 as the
human ceiling."""

import multiprocessing as mp
import os
import sys

import numpy as np
from scipy.fft import dct

import baseline as b
import beats as bt
import chordkey as ck
import features
import jointmeter as jm
import nnls as nn
import salami

CACHE = os.path.join(salami.DATA, "features")
NOTES = np.arange(nn.NOTE_LOW, nn.NOTE_HIGH + 1)
# the onset front end at 22050: half the frame and hop of the 44.1k one, so the same seconds
ONSET_FRAME, ONSET_HOP = 1024, 240


def mel_matrix(fft, rate, bands=40, low=60.0, high=8000.0):
    mel = lambda f: 2595 * np.log10(1 + f / 700)
    inv = lambda m: 700 * (10 ** (m / 2595) - 1)
    points = inv(np.linspace(mel(low), mel(high), bands + 2))
    hertz = np.arange(fft // 2) * rate / fft
    m = np.zeros((fft // 2, bands))
    for i in range(bands):
        lo, mid, hi = points[i: i + 3]
        m[:, i] = np.maximum(0, np.minimum((hertz - lo) / (mid - lo), (hi - hertz) / (hi - mid)))
    return m


def compute(song):
    path = os.path.join(CACHE, song + ".npz")
    if os.path.exists(path):
        return song
    try:
        samples = salami.audio(song)
    except Exception as e:  # noqa: BLE001
        print(song, "decode failed", e, file=sys.stderr)
        return None
    rate = salami.RATE
    onset = features.Spectra(samples, rate, ONSET_FRAME, ONSET_HOP, 2 * ONSET_FRAME, "hann")
    log_mag = np.log1p(100 * onset.mag)
    flux = np.concatenate([[0.0], np.maximum(np.diff(log_mag, axis=0), 0).sum(axis=1)])
    hop = onset.hop_seconds
    mfcc_frames = dct(np.log(onset.mag ** 2 @ mel_matrix(2 * ONSET_FRAME, rate) + 1e-6), axis=1, norm="ortho")[:, 1:14]
    del onset, log_mag
    g = jm.guesses(flux, hop)
    (bpm, meter), _ = g[0]
    # track stamps frame centers by the 44.1k sizes, which span the same seconds as these
    beat_times = bt.track(bt.onset_envelope(flux, hop), hop, bpm, 300)
    s = features.Spectra(samples, rate, 4096, 1024, 8192, "hann", min_hz=20, max_hz=11000)
    _, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(s.mag, rate, 8192)), 0.8)
    chroma = ck.frame_chroma(NOTES, act)
    np.savez(path, bpm=bpm, meter=meter, beats=beat_times,
             chroma=bt.beat_sync(chroma, s.hop_seconds, beat_times),
             mfcc=bt.beat_sync(mfcc_frames, hop, beat_times),
             duration=len(samples) / rate)
    return song


def build(workers=12):
    os.makedirs(CACHE, exist_ok=True)
    songs = salami.available()
    with mp.Pool(workers) as pool:
        for i, _ in enumerate(pool.imap_unordered(compute, songs)):
            if i % 20 == 0:
                print(i, file=sys.stderr, flush=True)


if __name__ == "__main__":
    build()
