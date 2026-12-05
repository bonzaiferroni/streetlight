"""The synthetic chords of ListenAnalysisTest."""
import numpy as np

G_MAJOR = [[55, 59, 62], [60, 64, 67], [62, 66, 69], [55, 59, 62]]
A_MINOR = [[57, 60, 64], [62, 65, 69], [64, 68, 71], [57, 60, 64]]


def wave_of(progression, bars=4, bpm=100.0, sample_rate=48000, harmonics=4):
    beats = [progression[bar % len(progression)] for bar in range(bars) for _ in range(4)]
    beat_samples = int(sample_rate * 60 / bpm)
    t = np.arange(beat_samples) / sample_rate
    envelope = np.minimum(1.0, t / 0.005) * np.exp(-t / 0.25)
    out = []
    for midis in beats:
        value = np.zeros(beat_samples)
        for midi in midis:
            hz = 440 * 2 ** ((midi - 69) / 12)
            for h in range(1, harmonics + 1):
                value += np.sin(2 * np.pi * hz * h * t) / h
        out.append(value * envelope * 0.3 / len(midis))
    return np.concatenate(out).astype(np.float32)
