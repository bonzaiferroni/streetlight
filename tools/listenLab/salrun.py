"""Salience melody on a MIR-1K subset, caching the path and its salience for voicing sweeps."""
import multiprocessing as mp, os, sys
import numpy as np
import mir1k, salience as sl

CACHE = os.path.join(mir1k.DATA, "..", "features")
TAG = sys.argv[1] if len(sys.argv) > 1 else "sal"
KW = eval(sys.argv[2]) if len(sys.argv) > 2 else {}

def compute(args):
    clip, ratio = args
    path = os.path.join(CACHE, f"{clip}.{ratio}.{TAG}.npz")
    if os.path.exists(path):
        return
    samples = mir1k.mix(clip, None if ratio == "voice" else float(ratio))
    times, midi, along = sl.melody(samples, mir1k.RATE, voicing=0.0, **KW)
    np.savez(path, times=times, midi=midi, along=along)

if __name__ == "__main__":
    items = [(c, r) for c in mir1k.clips()[::4] for r in ("voice", "5", "0", "-5")]
    with mp.Pool(16) as pool:
        list(pool.imap_unordered(compute, items))
