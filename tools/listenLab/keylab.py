"""Loads the best key features found so far and offers scoring of combined clips."""
import os
import numpy as np
import baseline as b
import chordkey as ck
import features
import nnls as nn
import sweep

NOTES = np.arange(nn.NOTE_LOW, nn.NOTE_HIGH + 1)


def rows():
    out = []
    for t, l, f in features.load():
        g = dict(np.load(os.path.join(features.FEATURES, t + ".nnls.npz")))
        fc = ck.frame_chroma(NOTES, g["notes_d0.8"])
        f["rec_triads"] = ck.recognized_chroma(fc, g["hop"], 1.0, qualities=("maj", "min"))
        f["rec_soft"] = ck.recognized_chroma(fc, g["hop"], 1.0, soft=0.05)
        f["nnls"] = g["chroma_nnls_d0.8"]
        out.append((t, l, f))
    return out


def log_probs(chroma, profile="albrecht", temperature=0.105):
    major, minor = sweep.PROFILES[profile]
    fits = b.key_fits(chroma, major, minor)
    p = b.softmax(fits, temperature)
    return np.log(p)
