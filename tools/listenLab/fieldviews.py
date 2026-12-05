"""Close views of one captured clip, for reading by ear where field.py's summary hides detail. The clip's features are
cached beside it as <clip>.field.npz.

    python fieldviews.py <clip> beats [first beat] [last beat]   chord and bass note per beat, a bar per cell
    python fieldviews.py <clip> shares                           each bar's chroma share of C F G A E D, bass and treble
    python fieldviews.py <clip> pooled                           sections pooled with their repeats aligned by whole bars
"""

import os
import sys

import numpy as np

import chordlab as cl
import field
import songsim as ss


def features(path):
    cache = os.path.splitext(path)[0] + ".field.npz"
    if os.path.exists(cache):
        return dict(np.load(cache))
    f = ss.analyze(field.load(path), field.RATE)
    np.savez(cache, **f)
    return f


def beats_view(f, lo=0, hi=None):
    b = f["beats"]
    hi = hi or len(b)
    s = cl.unit(f["treble"]) @ ss.TM.T + 0.25 * cl.unit(f["bass"])[:, ss.ROOTS]
    names = [cl.chord_name(i) for i in ss.MP[s.argmax(1)]]
    bass = [field.NAMES[i] for i in f["bass"].argmax(1)]
    for r in range(lo, hi, 16):
        print(f"{field.clock(b[r])} " + " | ".join(
            " ".join(f"{names[i]}/{bass[i]}".ljust(6) for i in range(q, min(q + 4, hi))) for q in range(r, min(r + 16, hi), 4)))


def shares_view(f):
    b = f["beats"]
    for name in ("bass", "treble"):
        print(name, "per bar: share of C F G A E D")
        for r in range(0, len(b) - 3, 4):
            v = f[name][r:r + 4].sum(0)
            v = v / (v.sum() + 1e-9)
            print(f"  {field.clock(b[r])}", " ".join(f"{v[i]:.2f}" for i in (0, 5, 7, 9, 4, 2)))


def bar_align(reference, other, bars=2):
    """The offset in beats, a whole number of bars within bars, where other's chroma agrees best with reference."""
    best, best_offset = -np.inf, 0
    for o in range(-4 * bars, 4 * bars + 1, 4):
        a, c = reference[max(0, -o):], other[max(0, o):]
        n = min(len(a), len(c))
        if n < 8:
            continue
        score = (cl.unit(a[:n]) * cl.unit(c[:n])).sum(1).mean()
        if score > best:
            best, best_offset = score, o
    return best_offset


def pooled_view(f, k=3):
    b = f["beats"]
    peaks, letters = ss.find_sections(f, k)
    merged, mletters = ss.merge_runs(peaks, letters)
    snapped = [int(np.ceil(p / 4)) * 4 for p in merged]
    edges = [0] + snapped + [len(b)]
    segments = list(zip(edges[:-1], edges[1:], mletters))
    prior = ss.key_prior(int(np.argmax(ss.keylab.log_probs(f["clip_chroma"]))))
    for i, (a, e, letter) in enumerate(segments):
        tre, bas = f["treble"][a:e].copy(), f["bass"][a:e].copy()
        offsets = []
        for j, (a2, e2, l2) in enumerate(segments):
            if j == i or l2 != letter:
                continue
            o = bar_align(f["treble"][a:e], f["treble"][a2:e2])
            offsets.append(o)
            for x in range(e - a):
                y = a2 + x + o
                if a2 <= y < e2:
                    tre[x] += f["treble"][y]
                    bas[x] += f["bass"][y]
        s = cl.unit(tre) @ ss.TM.T + 0.25 * cl.unit(bas)[:, ss.ROOTS] + prior
        chords = ss.MP[cl.viterbi(s / 0.05, 0.5)]
        bars = ["/".join(dict.fromkeys(cl.chord_name(c) for c in chords[q - a:min(q + 4, e) - a])) for q in range(a, e, 4)]
        print(f"{letter} {field.clock(b[a])} offsets {offsets}: " + " ".join(bars))


if __name__ == "__main__":
    f = features(sys.argv[1])
    view = sys.argv[2]
    if view == "beats":
        beats_view(f, *(int(x) for x in sys.argv[3:5]))
    elif view == "shares":
        shares_view(f)
    else:
        pooled_view(f)
