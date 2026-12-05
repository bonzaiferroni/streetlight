"""Per-frame chroma front ends without NNLS, cached, for comparison with NNLS in chord recognition."""
import multiprocessing as mp
import os
import sys

import numpy as np

import baseline as b
import features
import guitarset
import nnls as nn


def compute(item):
    track, label = item
    path = os.path.join(features.FEATURES, track + ".chromafront.npz")
    if os.path.exists(path):
        return
    s = features.Spectra(guitarset.audio(track), label["rate"], 8192, 2048, 16384, "hann", min_hz=55, max_hz=4000)
    plain = s.mag @ s.matrix
    peak = s.mag.max() or 1
    logc = np.log1p(1000 * s.mag / peak) @ s.matrix
    white = nn.whiten(nn.log_spectrum(s.mag, s.rate, 16384))
    midi = np.round(nn.log_axis()[0]).astype(int)
    fold = np.zeros((len(midi), 12))
    fold[np.arange(len(midi)), midi % 12] = 1
    bass_mask = midi < 52
    np.savez(path, plain=plain, log=logc, white=white @ fold,
             white_treble=(white * ~bass_mask) @ fold, white_bass=(white * bass_mask) @ fold)


if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "comp"]
    with mp.Pool(16) as pool:
        list(pool.imap_unordered(compute, items))
    print("done", file=sys.stderr)
