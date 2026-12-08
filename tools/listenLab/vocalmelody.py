"""The sung line read from Spleeter's vocal stem against the mix (MIR-1K, a quarter of the clips, voice mixed at +5, 0
and -5 dB over the accompaniment): the salience melody (6 harmonics, decay 0.6) on each, and voicing by the stem's
vocal share in place of salience against its median.

    python vocalmelody.py
"""

from concurrent.futures import ProcessPoolExecutor

import numpy as np

import melody as ml
import mir1k
import salience as sl
import spleeter as sp

RATIOS = (5.0, 0.0, -5.0)
LOW, HIGH = int(200 / sp.RATE * sp.N_FFT), int(4000 / sp.RATE * sp.N_FFT)


def one(clip):
    t_ref, ref = mir1k.pitch(clip)
    out = {}
    for ratio in RATIOS:
        x = mir1k.mix(clip, ratio)
        st, _, _ = sp.stems(x)
        v = (st["vocals"][:, LOW:HIGH].astype(np.float64) ** 2).sum(1)
        a = (st["accompaniment"][:, LOW:HIGH].astype(np.float64) ** 2).sum(1)
        share = 10 * np.log10((v + 1e-9) / (a + 1e-9))
        share_t = np.arange(len(share)) * sp.HOP / sp.RATE
        vocal = sp.separated(x)["vocals"]
        for source, samples in (("mix", x), ("stem", vocal)):
            times, midi, along = sl.melody(samples, mir1k.RATE, voicing=0.0, harmonics=6, alpha=0.6)
            idx = np.clip(np.searchsorted(times, t_ref), 0, len(midi) - 1)
            for voicing in (0.5, 0.7):
                e = np.where(along >= voicing * np.median(along), midi, np.nan)
                out[(ratio, source, f"salience {voicing}")] = ml.frame_scores(e[idx], ref)
            for db in (-10.0, -6.0, -3.0):
                voiced = np.interp(times, share_t, share) > db
                e = np.where(voiced, midi, np.nan)
                out[(ratio, source, f"share {db:+.0f} dB")] = ml.frame_scores(e[idx], ref)
    return out


def main():
    clips = mir1k.clips()[::4]
    with ProcessPoolExecutor(12) as pool:
        res = list(pool.map(one, clips, chunksize=4))
    for key in res[0]:
        rows = [r[key] for r in res]
        ratio, source, voicing = key
        print(f"{ratio:+.0f} dB {source:5} {voicing:16} RPA {np.mean([r['rpa'] for r in rows]):.3f} "
              f"OA {np.mean([r['oa'] for r in rows]):.3f} recall {np.mean([r['recall'] for r in rows]):.2f} "
              f"false {np.mean([r['false_alarm'] for r in rows]):.2f}", flush=True)


if __name__ == "__main__":
    main()
