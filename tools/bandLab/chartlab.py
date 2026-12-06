"""Chord followers compared on every song: the chord the band commits to before each beat against the chart."""
import numpy as np

import beatlab as bl
import chart as ch
import follow as fl
import songs

from band import BEAT


def truth_chord(truth, at):
    for c in truth["chords"]:
        if c["start"] <= at < c["end"]:
            return ch.CHORDS.index((c["root"], c["quality"]))
    return None


def run_song(name, follower):
    p, h = bl.heard_of(name)
    t = p.truth
    bpb = t["beatsPerBar"]
    clock = fl.DpFollower(**BEAT).run(h, 60 / t["uiBpm"], 0.0, t["end"] + 0.01, t["leadIn"] - 0.1)
    beats = clock.beats
    heard, committed, keys = follower.run(h, beats, bpb, 0, t["leadIn"] - 0.05, 4 * bpb)
    rows = []
    for k in range(len(committed) - 1):
        b = beats[k + 1]
        if b < t["leadIn"] + 2 * bpb * 60 / t["uiBpm"] - 0.1 or b > t["end"] - 0.1:
            continue
        period = beats[k + 1] - beats[k]
        truth = truth_chord(t, b + 0.15 * period)
        rows.append((truth, committed[k], heard[k + 1] if k + 1 < len(heard) else None, keys[k]))
    return rows, t


def score(rows, t):
    committed = np.mean([a == b for a, b, _, _ in rows])
    heard = np.mean([a == c for a, _, c, _ in rows])
    tonic = t["chords"][-1]["key"]
    key = np.mean([k is not None and ch.KEYS[k] == (tonic, t["chords"][-1]["mode"]) for *_, k in rows[-8:]])
    return committed, heard, key


if __name__ == "__main__":
    import sys
    configs = [("bar", dict(span="bar")), ("bar bass .5", dict(span="bar", bass_weight=0.5)), ("bar bass 1", dict(span="bar", bass_weight=1.0)),
               ("bar mel .5", dict(span="bar", melody_weight=0.5)), ("bar mel 1", dict(span="bar", melody_weight=1.0))]
    for label, kw in configs:
        make = lambda: ch.ChartFollower(**kw)
        line = []
        totals = []
        for name in songs.SONGS:
            rows, t = run_song(name, make())
            c, h, k = score(rows, t)
            totals.append((c, h))
            line.append(f"{name[:6]:>6s} {c:.2f}/{h:.2f}/{k:.0f}")
        print(f"{label:16s}", " ".join(line), f"| committed {np.mean([a for a, _ in totals]):.2f} heard {np.mean([b for _, b in totals]):.2f}")
