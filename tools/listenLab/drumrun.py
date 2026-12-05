"""Band-flux drum onsets on Groove beats, scored per class."""
import multiprocessing as mp, sys
import numpy as np
import drums as dr

BANDS = {"kick": (30, 150), "snare": (150, 1000), "hat": (5000, 16000)}

def one(row):
    samples, rate = dr.audio(row)
    times, hertz, mag = dr.spectrogram(samples, rate)
    log = np.log1p(100 * mag / (mag.max() or 1))
    truth = dr.hits(row)
    out = {}
    for c, (lo, hi) in BANDS.items():
        band = (hertz >= lo) & (hertz < hi)
        flux = np.concatenate([[0], np.maximum(np.diff(log[:, band], axis=0), 0).sum(axis=1)])
        for delta in (0.5, 1.0, 2.0):
            out[(c, delta)] = dr.onset_f(dr.peak_pick(flux, times, delta), truth[c])
    return out

if __name__ == "__main__":
    rows = dr.pieces("test")
    with mp.Pool(16) as pool:
        res = pool.map(one, rows)
    for key in sorted(res[0]):
        v = [r[key] for r in res]
        print(key, f"F={np.mean([x[0] for x in v]):.3f} P={np.mean([x[1] for x in v]):.3f} R={np.mean([x[2] for x in v]):.3f}")
    print("pieces", len(rows))
