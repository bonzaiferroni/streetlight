"""Reaching the note dictionary down to E1 for a bass guitar: does it cost a guitar anything? GuitarSet comp takes on
true beats, with the dictionary at E2 (spectrum from A1) and at E1 (spectrum from C1): key through recognized chords,
major/minor chords per beat alone, and the bass line's pitch class against the lowest string."""

import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import multiprocessing as mp

import numpy as np

import bassline as B
import beats as bt
import chordkey as ck
import chordlab as cl
import features
import guitarset
import keylab
import nnls as nn
import songsim as ss

CONFIGS = {"E2 dictionary": (33, 40), "E1 dictionary": (24, 28)}


def bass_path(w, notes, roots, top=55, jump=0.05, bonus=1.0):
    sel = notes <= top
    cand = notes[sel]
    e = np.log(w[:, sel] / (w[:, sel].max(1, keepdims=True) + 1e-12) + 1e-3)
    e = e + np.array([[bonus if (c % 12) == r else 0 for c in cand] for r in roots])
    k = len(cand)
    cost = -jump * np.abs(cand[:, None] - cand[None, :])
    score = e[0].copy()
    back = np.zeros((len(e), k), int)
    for t in range(1, len(e)):
        m = score[:, None] + cost
        back[t] = m.argmax(0)
        score = m.max(0) + e[t]
    p = np.zeros(len(e), int)
    p[-1] = score.argmax()
    for t in range(len(e) - 1, 0, -1):
        p[t - 1] = back[t, p[t]]
    return cand[p]


def one(item):
    track, label = item
    samples = guitarset.audio(track)
    beats = np.array([x["time"] for x in label["beats"]])
    sp = features.Spectra(samples, 44100, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    shift = 4096 / 44100
    truth = cl.truth_at(label["chords"], beats)
    edges = B.half_beats(label["beats"])
    mids = (edges[:-1] + edges[1:]) / 2
    ref = B.reference(label["notes"], mids)
    out = {}
    for name, (low_midi, note_low) in CONFIGS.items():
        nn.LOW_MIDI, nn.NOTE_LOW = low_midi, note_low
        notes, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(sp.mag, 44100, 16384)), 0.8)
        chroma = np.zeros((len(act), 12))
        treble, bass = np.zeros_like(chroma), np.zeros_like(chroma)
        for j, n in enumerate(notes):
            chroma[:, n % 12] += act[:, j]
            (treble if n >= 52 else bass)[:, n % 12] += act[:, j]
        key = int(np.argmax(keylab.log_probs(ck.recognized_chroma(chroma, sp.hop_seconds, 1.0, qualities=("maj", "min")))))
        f = dict(beats=beats, treble=bt.beat_sync(treble, sp.hop_seconds, beats - shift),
                 bass=bt.beat_sync(bass, sp.hop_seconds, beats - shift), chroma=None, clip_chroma=chroma.sum(0))
        f["clip_chroma"] = ck.recognized_chroma(chroma, sp.hop_seconds, 1.0, qualities=("maj", "min"))
        est = ss.chart(f, [], ["A"], pool=False)
        pairs = [(e, t) for e, t in zip(est, truth) if t is not None and t >= 0]
        frames = np.clip(np.round((edges - shift) / sp.hop_seconds).astype(int), 0, len(act) - 1)
        w = np.stack([act[a:max(a + 1, c)].mean(0) for a, c in zip(frames[:-1], frames[1:])])
        roots = [int(est[i]) // 2 for i in np.clip(np.searchsorted(beats, mids, side="right") - 1, 0, len(est) - 1)]
        line = bass_path(w, notes, roots)
        bp = [(e, r) for e, r in zip(line, ref) if r is not None]
        below = act[:, notes < 40].sum() / (act[:, notes <= 55].sum() + 1e-12)
        out[name + " share below E2"] = below
        out[name] = (key == label["key_index"], np.mean([e == t for e, t in pairs]) if pairs else np.nan,
                     np.mean([e % 12 == r % 12 for e, r in bp]), np.mean([e == r for e, r in bp]))
    return out


if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "comp"]
    with mp.Pool(12) as pool:
        res = pool.map(one, items)
    shares = np.array([r["E1 dictionary share below E2"] for r in res])
    print("guitar alone, share of low activation below E2 with the E1 dictionary: median %.2f, 90th %.2f, max %.2f"
          % (np.median(shares), np.percentile(shares, 90), shares.max()))
    for name in CONFIGS:
        k, c, p, e = np.nanmean([r[name] for r in res], axis=0)
        print(f"{name}: key {k:.3f}  chords {c:.3f}  bass pitch class {p:.3f}  bass exact {e:.3f}")
