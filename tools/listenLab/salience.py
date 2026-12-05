"""Predominant pitch in a mix, after Salamon & Gómez (Melodia): harmonic summation of spectral peaks over a fine pitch
grid, a Viterbi path that keeps the line continuous, and voicing by the path's salience."""

import numpy as np
from scipy.ndimage import maximum_filter1d

BINS_PER_SEMITONE = 5
LOW_MIDI, HIGH_MIDI = 40.0, 88.0  # E2 .. E6, a singing range with room


def pitch_grid():
    return np.arange(LOW_MIDI, HIGH_MIDI, 1 / BINS_PER_SEMITONE)


def spectra(samples, rate, frame=4096, hop=441, fft=8192):
    count = (len(samples) - frame) // hop + 1
    index = np.arange(frame)[None, :] + hop * np.arange(count)[:, None]
    mag = np.abs(np.fft.rfft(samples[index] * np.hanning(frame)[None, :], n=fft, axis=1))
    times = (np.arange(count) * hop + frame / 2) / rate
    return times, mag


def salience(mag, rate, fft=8192, harmonics=12, alpha=0.8, beta=1.0, peak_floor_db=40.0):
    """(frames, pitch bins): for each candidate pitch, the sum over its harmonics of the spectral peak near each
    harmonic, weighted alpha^(h-1), magnitudes raised to beta. Only local spectral peaks within peak_floor_db of the
    frame's loudest count."""
    peaks = (mag == maximum_filter1d(mag, 3, axis=1)) & (mag > mag.max(axis=1, keepdims=True) * 10 ** (-peak_floor_db / 20))
    p = np.where(peaks, mag, 0.0) ** beta
    # a harmonic may fall a bin either side of its nominal bin
    p = maximum_filter1d(p, 3, axis=1)
    hz = 440 * 2 ** ((pitch_grid() - 69) / 12)
    sal = np.zeros((len(mag), len(hz)))
    for h in range(1, harmonics + 1):
        bins = np.round(h * hz * fft / rate).astype(int)
        ok = bins < p.shape[1]
        sal[:, ok] += alpha ** (h - 1) * p[:, bins[ok]]
    return sal


def track(sal, jump_cost=0.05, max_jump_semitones=12):
    """The Viterbi path of pitch bins through log salience, each frame's jump costing jump_cost per bin."""
    n, k = sal.shape
    log_sal = np.log(sal / (sal.max(axis=1, keepdims=True) + 1e-12) + 1e-3)
    reach = max_jump_semitones * BINS_PER_SEMITONE
    offsets = np.arange(-reach, reach + 1)
    cost = -jump_cost * np.abs(offsets)
    score = log_sal[0].copy()
    back = np.zeros((n, k), int)
    for t in range(1, n):
        best = np.full(k, -np.inf)
        arg = np.zeros(k, int)
        for o, c in zip(offsets, cost):
            src = np.arange(k) - o
            ok = (src >= 0) & (src < k)
            cand = np.full(k, -np.inf)
            cand[ok] = score[src[ok]] + c
            better = cand > best
            best[better] = cand[better]
            arg[better] = src[better]
        score = best + log_sal[t]
        back[t] = arg
    path = np.zeros(n, int)
    path[-1] = int(np.argmax(score))
    for t in range(n - 1, 0, -1):
        path[t - 1] = back[t, path[t]]
    return path


def melody(samples, rate, voicing=0.5, **kwargs):
    """(times, midi or NaN): the tracked predominant pitch, unvoiced where its salience falls under voicing times the
    median salience along the path."""
    times, mag = spectra(samples, rate)
    sal = salience(mag, rate, **kwargs)
    path = track(sal)
    along = sal[np.arange(len(path)), path]
    midi = pitch_grid()[path].astype(float)
    midi[along < voicing * np.median(along)] = np.nan
    return times, midi, along
