"""Caches YIN per solo take, then scores melody variants."""
import multiprocessing as mp
import os
import sys

import numpy as np

import features
import guitarset
import melody as ml


def compute(item):
    track, label = item
    path = os.path.join(features.FEATURES, track + ".yin.npz")
    if os.path.exists(path):
        return
    times, hertz, conf, rms = ml.yin(guitarset.audio(track), label["rate"])
    np.savez(path, times=times, hertz=hertz, conf=conf, rms=rms)


if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "solo"]
    with mp.Pool(16) as pool:
        list(pool.imap_unordered(compute, items))
    print("done", file=sys.stderr)
