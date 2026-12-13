"""The analyzer's YIN, ported from MusicAnalyzer.kt, to try pitch variants on a dump's audio.

frames(audio, threshold) gives (seconds, hertz or None, cmndf minimum, rms) per hop, as PitchFrame holds them.
"""
import subprocess

import numpy as np

RATE, FRAME, WINDOW, HOP = 48000, 2048, 1024, 480
MIN_HZ, MAX_HZ = 60, 1100


def decode(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(np.float64)


def cmndf_frames(x):
    """The cumulative mean normalized difference of each frame, with its rms and seconds."""
    min_lag, max_lag = RATE // MAX_HZ, RATE // MIN_HZ
    out = []
    for start in range(0, len(x) - FRAME, HOP):
        buf = x[start:start + FRAME]
        sq = np.concatenate([[0], np.cumsum(buf * buf)])
        corr = np.correlate(buf[:max_lag + WINDOW], buf[:WINDOW], mode="valid")[:max_lag + 1]
        lags = np.arange(max_lag + 1)
        diff = sq[WINDOW] + (sq[lags + WINDOW] - sq[lags]) - 2 * corr
        diff[0] = 0
        run = np.cumsum(diff[1:])
        cm = np.ones(max_lag + 1)
        cm[1:] = np.where(run > 0, diff[1:] * lags[1:] / np.where(run > 0, run, 1), 1)
        out.append(((start + FRAME / 2) / RATE, cm, np.sqrt(sq[-1] / FRAME)))
    return out, min_lag, max_lag


def pick(cm, min_lag, max_lag, threshold):
    """The period YIN picks under [threshold], or None, with the dip's depth."""
    below = np.nonzero(cm[min_lag:max_lag + 1] < threshold)[0]
    if not len(below):
        return None, cm[min_lag:max_lag + 1].min()
    lag = min_lag + below[0]
    while lag < max_lag and cm[lag + 1] < cm[lag]:
        lag += 1
    a, b, c = cm[lag - 1], cm[lag], cm[min(lag + 1, max_lag)]
    shift = 0.5 * (a - c) / (a - 2 * b + c) if a - 2 * b + c else 0
    return lag + shift, b


def frames(x, threshold=0.15, cached=None):
    cms, lo, hi = cached or cmndf_frames(x)
    out = []
    for sec, cm, rms in cms:
        period, depth = pick(cm, lo, hi, threshold)
        out.append(dict(seconds=sec, hertz=RATE / period if period else None, confidence=1 - depth, rms=rms))
    return out
