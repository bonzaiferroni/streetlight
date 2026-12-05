"""The groove: hits folded onto a 16-step bar grid and voted across bars, scored against the same folding of the MIDI.
Also the tempo estimator on drum audio."""
import multiprocessing as mp, sys
import numpy as np
import baseline as b, beats as bt, drums as dr

d = np.load(dr.os.path.join(dr.DATA, "..", "templates.npz"))
W, LABELS = d["w"], d["labels"]
PICK = {"kick": (1.0, "act"), "snare": (1.0, "rise"), "hat": (0.5, "rise")}


def fold(onsets, bar_seconds, steps=16, start=0.0, min_share=0.5):
    """(steps,) bool: steps hit in at least min_share of the bars."""
    bars = int(np.floor((onsets.max() if len(onsets) else 0) / bar_seconds)) + 1 if len(onsets) else 1
    grid = np.zeros((bars, steps), bool)
    step = bar_seconds / steps
    for t in onsets:
        k = int(np.round((t - start) / step))
        if k < 0:
            continue
        grid[min(bars - 1, k // steps), k % steps] = True
    full = grid[:-1] if bars > 2 else grid
    return full.mean(axis=0) >= min_share


def one(row):
    samples, rate = dr.audio(row)
    times, hertz, mag = dr.spectrogram(samples, rate)
    v = (mag @ dr.band_matrix(hertz)).T
    h, _ = dr.nmf_activations(v, W, free=0)
    truth = dr.hits(row)
    bpm = float(row["bpm"])
    bar = 4 * 60 / bpm
    out = {}
    for c, (delta, mode) in PICK.items():
        act = h[LABELS == c].sum(0)
        act = act / (act.max() + 1e-9)
        curve = act if mode == "act" else np.concatenate([[0], np.maximum(np.diff(act), 0)])
        est = dr.peak_pick(curve, times, delta)
        out[c] = (fold(est, bar) == fold(truth[c], bar)).mean()
        out[c + " exact bar"] = float((fold(est, bar) == fold(truth[c], bar)).all())
    # tempo from the drum audio with the GuitarSet-tuned estimator (its own 44.1k front end)
    sub = samples
    f = b.Frames(sub, rate)
    log = np.log1p(100 * np.abs(np.fft.rfft(np.stack([sub[i * 480:i * 480 + 2048] * np.hanning(2048) for i in range((len(sub) - 2048) // 480 + 1)]), n=4096, axis=1))[:, :2048])
    flux = np.concatenate([[0], np.maximum(np.diff(log, axis=0), 0).sum(axis=1)])
    g = b.tempo_guesses(flux, 480 / rate, **bt.BEST_TEMPO)
    out["tempo"] = abs(g[0][0] - bpm) <= 0.04 * bpm
    out["tempo octave"] = any(abs(g[0][0] - bpm * k) <= 0.04 * bpm * k for k in (0.5, 1, 2))
    return out


if __name__ == "__main__":
    rows = dr.pieces("test")
    with mp.Pool(16) as pool:
        res = pool.map(one, rows)
    for k in res[0]:
        print(f"{k:16s} {np.mean([r[k] for r in res]):.3f}")
