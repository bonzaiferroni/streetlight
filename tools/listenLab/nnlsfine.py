"""NNLS note activations at a 512 hop for the solo takes, for top-note melody."""
import multiprocessing as mp, os
import numpy as np
import features, guitarset, nnls as nn

def compute(item):
    track, label = item
    path = os.path.join(features.FEATURES, track + ".nnlsfine.npz")
    if os.path.exists(path):
        return
    s = features.Spectra(guitarset.audio(track), label["rate"], 8192, 512, 16384, "hann", min_hz=20, max_hz=20000)
    _, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(s.mag, s.rate, 16384)), 0.8)
    np.savez(path, act=act.astype(np.float32), hop=s.hop_seconds, center=4096 / label["rate"])

if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "solo"]
    with mp.Pool(16) as pool:
        list(pool.imap_unordered(compute, items))
