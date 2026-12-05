"""Key through recognized chords: per-window chroma, matched against chord templates, the matched chords' tones
counted by duration and scored against key profiles."""
import numpy as np

import nnls as nn
from chords import QUALITY

TEMPLATE_QUALITIES = ("maj", "min", "7", "maj7", "min7")


def templates(qualities=TEMPLATE_QUALITIES):
    names, rows = [], []
    for root in range(12):
        for q in qualities:
            t = np.zeros(12)
            for i in QUALITY[q]:
                t[(root + i) % 12] = 1
            names.append((root, q))
            rows.append(t / np.linalg.norm(t))
    return names, np.array(rows)


def frame_chroma(notes, activations):
    c = np.zeros((len(activations), 12))
    for j, n in enumerate(notes):
        c[:, n % 12] += activations[:, j]
    return c


def recognized_chroma(chroma_frames, hop, window_seconds=1.0, qualities=TEMPLATE_QUALITIES, soft=None):
    """The pitch-class histogram of the chords recognized in each window, each window's chord counted once (or, with
    soft as a temperature, as a softmax over templates)."""
    names, t = templates(qualities)
    per = max(1, int(round(window_seconds / hop)))
    total = np.zeros(12)
    for start in range(0, len(chroma_frames), per):
        w = chroma_frames[start:start + per].sum(axis=0)
        norm = np.linalg.norm(w)
        if norm == 0:
            continue
        sims = t @ (w / norm)
        if soft:
            p = np.exp((sims - sims.max()) / soft)
            total += (p / p.sum()) @ t * norm
        else:
            total += t[np.argmax(sims)] * norm
    return total / (np.linalg.norm(total) or 1)
