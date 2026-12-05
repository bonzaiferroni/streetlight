"""Chord recognition on GuitarSet comp clips against the lead sheet chords: per-frame chroma matched to major and minor
triads, smoothed by an HMM (Viterbi). Scored per frame on the major/minor vocabulary (MIREX majmin), 7 counting as
major and hdim7 left out, and on root alone."""

import os

import numpy as np

import features
import guitarset
import nnls as nn

NOTES = np.arange(nn.NOTE_LOW, nn.NOTE_HIGH + 1)
CHROMA_HOP = 2048 / 44100
CHROMA_CENTER = 4096 / 44100  # an 8192 frame's center
MAJMIN = {"maj": 0, "7": 0, "min": 1}


def chord_index(label):
    """root * 2 + (0 major, 1 minor), or None for a chord outside the vocabulary."""
    if ":" not in label:
        return None
    root, quality = label.split(":")
    quality = quality.split("/")[0].split("(")[0]
    if quality not in MAJMIN:
        return None
    return guitarset.PITCH[root] * 2 + MAJMIN[quality]


def chord_name(i):
    return f"{['C', 'C#', 'D', 'Eb', 'E', 'F', 'F#', 'G', 'Ab', 'A', 'Bb', 'B'][i // 2]}{'m' if i % 2 else ''}"


def truth_at(chords, times):
    starts = np.array([c["time"] for c in chords])
    idx = np.clip(np.searchsorted(starts, times, side="right") - 1, 0, len(chords) - 1)
    return [chord_index(chords[i]["value"]) for i in idx]


def triad_templates(third_weight=1.0, fifth_weight=1.0, root_weight=1.0):
    t = np.zeros((24, 12))
    for root in range(12):
        for mode, third in ((0, 4), (1, 3)):
            t[root * 2 + mode, root] = root_weight
            t[root * 2 + mode, (root + third) % 12] = third_weight
            t[root * 2 + mode, (root + 7) % 12] = fifth_weight
    return t / np.linalg.norm(t, axis=1, keepdims=True)


def frame_chroma(activations, low=None, high=None):
    """Pitch classes of the NNLS note activations between midi low and high."""
    c = np.zeros((len(activations), 12))
    for j, n in enumerate(NOTES):
        if (low is None or n >= low) and (high is None or n < high):
            c[:, n % 12] += activations[:, j]
    return c


def unit(x):
    return x / (np.linalg.norm(x, axis=-1, keepdims=True) + 1e-9)


def viterbi(log_emission, self_prob):
    """The most likely state path through log_emission (frames, states) with a self-transition of self_prob and the
    rest shared evenly."""
    n, k = log_emission.shape
    stay, move = np.log(self_prob), np.log((1 - self_prob) / (k - 1))
    score = log_emission[0].copy()
    back = np.zeros((n, k), int)
    for t in range(1, n):
        best_other = np.argmax(score)
        from_self = score + stay
        from_best = score[best_other] + move
        back[t] = np.where(from_self >= from_best, np.arange(k), best_other)
        score = np.maximum(from_self, from_best) + log_emission[t]
    path = np.zeros(n, int)
    path[-1] = int(np.argmax(score))
    for t in range(n - 1, 0, -1):
        path[t - 1] = back[t, path[t]]
    return path


def accuracy(est, truth):
    """(majmin, root) share of frames right, over frames whose truth is in the vocabulary."""
    pairs = [(e, t) for e, t in zip(est, truth) if t is not None]
    if not pairs:
        return np.nan, np.nan
    return (np.mean([e == t for e, t in pairs]), np.mean([e // 2 == t // 2 for e, t in pairs]))


def rows(style="comp"):
    out = []
    for track, label in guitarset.tracks():
        if label["style"] != style:
            continue
        g = dict(np.load(os.path.join(features.FEATURES, track + ".nnls.npz")))
        times = np.arange(len(g["notes_d0.8"])) * CHROMA_HOP + CHROMA_CENTER
        out.append((track, label, g, times))
    return out


# extended templates: (intervals, majmin index offset 0 major / 1 minor)
EXTENDED = {"maj": ([0, 4, 7], 0), "min": ([0, 3, 7], 1), "7": ([0, 4, 7, 10], 0), "maj7": ([0, 4, 7, 11], 0),
            "min7": ([0, 3, 7, 10], 1), "hdim7": ([0, 3, 6, 10], 1), "maj6": ([0, 4, 7, 9], 0),
            "9": ([0, 4, 7, 10, 2], 0), "sus4": ([0, 5, 7], 0), "sus2": ([0, 2, 7], 0)}


def extended_templates(qualities):
    """(templates, majmin index of each, root of each)."""
    rows, mapping, roots = [], [], []
    for root in range(12):
        for q in qualities:
            intervals, mode = EXTENDED[q]
            t = np.zeros(12)
            for i in intervals:
                t[(root + i) % 12] = 1
            rows.append(t / np.linalg.norm(t))
            mapping.append(root * 2 + mode)
            roots.append(root)
    return np.array(rows), np.array(mapping), np.array(roots)


def viterbi_positions(log_emission, stay_by_beat):
    """viterbi with a self-transition that depends on each frame: stay_by_beat[t] is the chance of keeping the chord
    into frame t, so changes can be cheap on bar lines and dear elsewhere."""
    n, k = log_emission.shape
    score = log_emission[0].copy()
    back = np.zeros((n, k), int)
    for t in range(1, n):
        stay, move = np.log(stay_by_beat[t]), np.log((1 - stay_by_beat[t]) / (k - 1))
        best_other = np.argmax(score)
        from_self = score + stay
        from_best = score[best_other] + move
        back[t] = np.where(from_self >= from_best, np.arange(k), best_other)
        score = np.maximum(from_self, from_best) + log_emission[t]
    path = np.zeros(n, int)
    path[-1] = int(np.argmax(score))
    for t in range(n - 1, 0, -1):
        path[t - 1] = back[t, path[t]]
    return path
