"""The chord HMM's emission and stay settings swept on the assembled songs (true grid), alone and pooled: does the
setting that holds the short, pushed chords of a live capture cost the GuitarSet chain anything?"""

import multiprocessing as mp

import numpy as np

import songsim as ss

SETTINGS = [(0.25, 0.05, 0.5), (0.25, 0.03, 0.5), (0.25, 0.03, 0.3), (0.35, 0.05, 0.5), (0.25, 0.05, 0.3), (0.25, 0.07, 0.5), (0.15, 0.05, 0.5)]


def one(args):
    pair, rotation = args
    samples, parts = ss.assemble(pair, rotation)
    f = ss.analyze(samples, true_beats=np.array([t for p in parts for t in p[4]]))
    true_peaks = [int(np.argmin(np.abs(f["beats"] - p[1]))) for p in parts[1:]]
    out = {}
    for bw, t, st in SETTINGS:
        kw = dict(bass_weight=bw, temperature=t, stay=st, key_by_letter=True)
        out[(bw, t, st, "alone")] = ss.score_chart(f, ss.chart(f, true_peaks, list(ss.FORM), pool=False, **kw), parts)
        out[(bw, t, st, "pooled")] = ss.score_chart(
            f, ss.chart(f, true_peaks, list(ss.FORM), align_repeats=False, **kw), parts)
    return out


if __name__ == "__main__":
    jobs = [(p, r) for p in ss.PAIRS for r in range(6)]
    with mp.Pool(10) as pool:
        res = pool.map(one, jobs)
    for k in res[0]:
        print(k, round(float(np.mean([r[k] for r in res])), 3))
