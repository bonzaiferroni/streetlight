"""Pitch-class content of chord labels in Harte syntax, as GuitarSet and Music Studio notation give them."""
import numpy as np
from guitarset import PITCH

QUALITY = {"maj": [0, 4, 7], "min": [0, 3, 7], "7": [0, 4, 7, 10], "maj7": [0, 4, 7, 11], "min7": [0, 3, 7, 10],
           "hdim7": [0, 3, 6, 10], "dim": [0, 3, 6], "dim7": [0, 3, 6, 9], "sus2": [0, 2, 7], "sus4": [0, 5, 7],
           "maj6": [0, 4, 7, 9], "min6": [0, 3, 7, 9], "9": [0, 4, 7, 10, 2], "aug": [0, 4, 8]}


def pitch_classes(label):
    if label in ("N", "X"):
        return []
    root, _, rest = label.partition(":")
    quality = rest.split("(")[0].split("/")[0] or "maj"
    return [(PITCH[root] + i) % 12 for i in QUALITY.get(quality, QUALITY["maj"])]


def chord_chroma(chords):
    """Duration-weighted pitch-class histogram of a chord list, of unit length."""
    c = np.zeros(12)
    for ch in chords:
        for pc in pitch_classes(ch["value"]):
            c[pc] += ch["duration"]
    return c / (np.linalg.norm(c) or 1)
