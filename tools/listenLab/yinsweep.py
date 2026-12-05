import multiprocessing as mp, os, sys
import numpy as np
import features, guitarset, melody as ml

def compute(args):
    track, label, th = args
    path = os.path.join(features.FEATURES, f"{track}.yin{th}.npz")
    if not os.path.exists(path):
        times, hertz, conf, rms = ml.yin(guitarset.audio(track), label["rate"], threshold=th)
        np.savez(path, times=times, hertz=hertz, conf=conf, rms=rms)

if __name__ == "__main__":
    items = [(t, l, th) for t, l in guitarset.tracks() if l["style"] == "solo" for th in (0.1, 0.25, 0.35)]
    with mp.Pool(16) as pool:
        list(pool.imap_unordered(compute, items))
