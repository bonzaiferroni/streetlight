"""YIN on MIR-1K voice alone and in mixes, cached."""
import multiprocessing as mp, os, sys
import numpy as np
import melody as ml, mir1k

CACHE = os.path.join(mir1k.DATA, "..", "features")

def compute(args):
    clip, ratio = args
    path = os.path.join(CACHE, f"{clip}.{ratio}.yin.npz")
    if os.path.exists(path):
        return
    samples = mir1k.mix(clip, None if ratio == "voice" else float(ratio))
    times, hertz, conf, rms = ml.yin(samples, mir1k.RATE, threshold=0.25)
    np.savez(path, times=times, hertz=hertz, conf=conf, rms=rms)

if __name__ == "__main__":
    os.makedirs(CACHE, exist_ok=True)
    items = [(c, r) for c in mir1k.clips()[::4] for r in ("voice", "5", "0", "-5")]
    with mp.Pool(16) as pool:
        list(pool.imap_unordered(compute, items))
