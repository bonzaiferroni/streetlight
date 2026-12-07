"""Truth for a reference set: the chart of `data/listen/refs/<song>.chart.json` aligned to the official audio, each
section's start found on its beats, then carried onto the capture by the offset between the two recordings. A chart
whose sections share one progression gives no chords to fit, and marks its sections by ear (`ear`, on the official
clock) instead; the ear's marks are kept in the truth either way.

    python reference.py new-slang

Writes `data/listen/refs/<song>.truth.json`: the capture's offset, the music's start in each recording, and each
section's name, start and bars on the capture's clock.
"""

import json
import os
import sys

import numpy as np
from scipy.signal import correlate

import field
import songsim as ss

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
RATE = field.RATE
PITCH = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def chord_template(name):
    minor = name.endswith("m")
    root = PITCH[name[0]] + (1 if "#" in name else -1 if "b" in name[1:2] else 0)
    t = np.zeros(12)
    t[[root % 12, (root + (3 if minor else 4)) % 12, (root + 7) % 12]] = 1
    return t / np.linalg.norm(t), root % 12


def onset_envelope(samples, hop=441):
    frames = samples[:len(samples) // hop * hop].reshape(-1, hop)
    e = np.log1p(1000 * np.sqrt((frames ** 2).mean(axis=1)))
    d = np.maximum(np.diff(e, prepend=e[0]), 0)
    return (d - d.mean()) / d.std(), hop / RATE


def offset_seconds(official, capture):
    """The seconds the capture runs behind the official recording, from their onset envelopes."""
    eo, hop = onset_envelope(official)
    ec, _ = onset_envelope(capture)
    head = eo[:int(60 / hop)]
    return float(np.argmax(correlate(ec, head, mode="valid")) * hop)


def music_start(samples, floor_db=-60.0, hold=0.5):
    """The first time the official recording holds above [floor_db] for [hold] seconds: it is digitally silent before."""
    hop = int(0.01 * RATE)
    frames = samples[:len(samples) // hop * hop].reshape(-1, hop)
    db = 20 * np.log10(np.sqrt((frames ** 2).mean(axis=1)) + 1e-10)
    loud = db > floor_db
    run = int(hold / 0.01)
    for i in range(len(loud) - run):
        if loud[i:i + run].all():
            return i * 0.01
    return 0.0


def align(chroma, bass, chords):
    """The beat each chord of [chords] starts on, a monotonic path through the beats that best fits their templates."""
    names = sorted(set(chords))
    temps = {n: chord_template(n) for n in names}
    norm = chroma / (np.linalg.norm(chroma, axis=1, keepdims=True) + 1e-9)
    bnorm = bass / (bass.sum(axis=1, keepdims=True) + 1e-9)
    fit = {n: norm @ t + 0.5 * bnorm[:, r] for n, (t, r) in temps.items()}
    stack = np.stack([fit[n] for n in names], axis=1) * 8
    logp = stack - np.log(np.exp(stack).sum(axis=1, keepdims=True))
    obs = np.stack([logp[:, names.index(c)] for c in chords], axis=1)
    beats, states = obs.shape
    score = np.full((beats, states), -np.inf)
    back = np.zeros((beats, states), dtype=int)
    score[0, 0] = obs[0, 0]
    for t in range(1, beats):
        stay = score[t - 1]
        move = np.concatenate([[-np.inf], score[t - 1, :-1]])
        back[t] = move > stay
        score[t] = np.maximum(stay, move) + obs[t]
    s = states - 1
    starts = [0] * states
    for t in range(beats - 1, 0, -1):
        if back[t, s]:
            starts[s] = t
            s -= 1
    return starts


def seconds_of(clock):
    minutes, _, secs = clock.partition(":")
    return int(minutes) * 60 + float(secs)


def chart_sections(ref, f):
    """The sections the chart's chords fit to the beats of [f], with the chords each beat holds."""
    chords, owners = [], []
    for index, (_, text) in enumerate(ref["sections"]):
        for chord in text.split():
            if chords and chords[-1] == chord and owners[-1] == index:
                continue
            chords.append(chord)
            owners.append(index)
    starts = align(f["chroma"], f["bass"], chords)
    beats = [starts[owners.index(index)] for index in range(len(ref["sections"]))]
    perbeat = [chords[max(i for i, b in enumerate(starts) if b <= t)] for t in range(len(f["beats"]))]
    return [name for name, _ in ref["sections"]], beats, perbeat


def ear_sections(ref, f, start):
    """The sections the navigator marked by ear, on the official clock, each on its nearest beat, the first on the
    music's start."""
    beats = f["beats"]
    times = [max(start, seconds_of(clock)) for _, clock in ref["ear"]]
    return [name for name, _ in ref["ear"]], [int(np.argmin(np.abs(beats - t))) for t in times]


def main(song):
    with open(os.path.join(ROOT, "refs", f"{song}.chart.json")) as f:
        ref = json.load(f)
    official = field.load(os.path.join(ROOT, ref["official"]))
    capture = field.load(os.path.join(ROOT, ref["capture"]))
    offset = offset_seconds(official, capture)
    start = music_start(official)
    f = ss.analyze(official, RATE)
    beats = f["beats"]
    perbeat = None
    if "sections" in ref:
        names, starts, perbeat = chart_sections(ref, f)
        source = "chart"
    else:
        names, starts = ear_sections(ref, f, start)
        source = "ear"
    sections = [dict(name=name, beat=b, official=float(beats[b]), capture=float(beats[b] + offset))
                for name, b in zip(names, starts)]
    ends = [s["beat"] for s in sections[1:]] + [len(beats)]
    for s, end in zip(sections, ends):
        s["bars"] = (end - s["beat"]) / ref["meter"]
    truth = dict(offset=offset, official_start=start, capture_start=start + offset, bpm=f["bpm"], source=source,
                 sections=sections)
    if "ear" in ref:
        truth["ear"] = [dict(name=name, capture=seconds_of(clock) + offset) for name, clock in ref["ear"]]
    with open(os.path.join(ROOT, "refs", f"{song}.truth.json"), "w") as out:
        json.dump(truth, out, indent=2)
    print(f"capture runs {offset:.2f}s behind; music starts at {start:.2f}s official, {start + offset:.2f}s capture; "
          f"{f['bpm']:.1f} bpm; sections by {source}")
    for s in sections:
        print(f"  {s['name']:15} {field.clock(s['capture'])}  {s['bars']:5.2f} bars")
    if perbeat:
        for s, end in zip(sections, ends):
            bars = ["/".join(dict.fromkeys(perbeat[q:q + 4])) for q in range(s["beat"], end, 4)]
            print(f"  {s['name']}: {' '.join(bars)}")


if __name__ == "__main__":
    main(sys.argv[1])
