"""Key and chords from transcribed notes.

A note is (start, end, pitch, instrument) with times in beats. The key comes from the duration-weighted pitch classes
against the Krumhansl-Kessler profiles; chords from each beat's pitch classes against triad templates, smoothed by a
Viterbi pass whose changes cost less on bar lines.
"""
import numpy as np

NAMES_SHARP = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
NAMES_FLAT = ["C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"]
MAJOR_PROFILE = np.array([6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88])
MINOR_PROFILE = np.array([6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17])
FLAT_MAJOR_TONICS = {5, 10, 3, 8, 1, 6}  # F Bb Eb Ab Db Gb

# chord qualities as (suffix, intervals, weight); a seventh must beat its triad by its own weight to be named
QUALITIES = [("", (0, 4, 7), 1.0), ("m", (0, 3, 7), 1.0)]
NO_CHORD = 0.15  # the similarity below which a beat holds no chord
STAY = 0.35  # what a change of chord costs within a bar
STAY_ON_BAR = 0.12  # what it costs on a bar line


def chroma(notes, start, end):
    """Duration-weighted pitch classes of [notes] sounding between [start] and [end] beats."""
    c = np.zeros(12)
    for s, e, p, _ in notes:
        overlap = min(e, end) - max(s, start)
        if overlap > 0:
            c[p % 12] += overlap
    return c


def key_of(notes):
    """(tonic pitch class, "Major" | "Minor", confidence) of [notes]."""
    c = chroma(notes, -1e9, 1e9)
    scores = []
    for tonic in range(12):
        for mode, profile in (("Major", MAJOR_PROFILE), ("Minor", MINOR_PROFILE)):
            scores.append((np.corrcoef(c, np.roll(profile, tonic))[0, 1], tonic, mode))
    scores.sort(reverse=True)
    best, runner = scores[0], scores[1]
    return best[1], best[2], float(best[0] - runner[0])


def spelled(pitch_class, key_tonic, key_mode):
    """The letter name of [pitch_class], with flats in flat keys."""
    major = key_tonic if key_mode == "Major" else (key_tonic + 3) % 12
    names = NAMES_FLAT if major in FLAT_MAJOR_TONICS else NAMES_SHARP
    return names[pitch_class % 12]


def templates():
    out = []
    for root in range(12):
        for suffix, intervals, _ in QUALITIES:
            t = np.zeros(12)
            for i in intervals:
                t[(root + i) % 12] = 1.0
            t[root] += 0.5  # the root weighs most
            out.append((root, suffix, t / np.linalg.norm(t)))
    return out


def chords_of(notes, bass_notes, beats, beats_per_bar):
    """A chord (root, suffix) or None for each beat in range([beats]), from [notes] and the lowest of [bass_notes]."""
    ts = templates()
    states = len(ts) + 1  # the last state is no chord
    emit = np.zeros((beats, states))
    for b in range(beats):
        c = chroma(notes, b, b + 1)
        low = chroma(bass_notes, b, b + 1)
        if low.sum() > 0:
            c = c / (c.sum() or 1) + 0.5 * low / low.sum()
        norm = np.linalg.norm(c)
        if norm == 0:
            emit[b, -1] = 1.0
            continue
        c = c / norm
        emit[b, :-1] = [t @ c for _, _, t in ts]
        emit[b, -1] = NO_CHORD
    # Viterbi on similarity minus change costs
    score = emit[0].copy()
    back = np.zeros((beats, states), dtype=int)
    for b in range(1, beats):
        cost = STAY_ON_BAR if b % beats_per_bar == 0 else STAY
        best = int(np.argmax(score))
        stay = score
        move = score[best] - cost
        back[b] = np.where(stay >= move, np.arange(states), best)
        score = np.maximum(stay, move) + emit[b]
    path = [int(np.argmax(score))]
    for b in range(beats - 1, 0, -1):
        path.append(back[b, path[-1]])
    path.reverse()
    return [None if s == len(ts) else (ts[s][0], ts[s][1]) for s in path]
