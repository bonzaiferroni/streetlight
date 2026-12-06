"""What the band hears: frame features of the input, each stamped with the second it becomes available live (the end
of its window), so the conductor reads only what a live listener would have."""
from dataclasses import dataclass

import numpy as np
from scipy.ndimage import maximum_filter1d

import tones as tn

SR = tn.SR
HOP = 256
LOW_MIDI, HIGH_MIDI = 48, 84            # C3 to C6: the sung range, kept above most guitar bass
VOICING = 0.3
ODD_SHARE = 0.15


@dataclass
class Heard:
    times: np.ndarray        # frame centers
    ready: np.ndarray        # seconds each frame becomes available
    flux: np.ndarray         # log spectral flux, onset strength
    rms: np.ndarray
    chroma: np.ndarray       # (frames, 12), long window
    bass: np.ndarray         # (frames, 12), below 160 Hz
    pitch: np.ndarray        # predominant midi (fractional) or NaN
    salience: np.ndarray     # its strength against the frame's median


def frames_of(samples, size):
    padded = np.concatenate([np.zeros(size), samples])
    count = (len(samples)) // HOP
    index = np.arange(size)[None, :] + HOP * np.arange(count)[:, None]
    index = np.minimum(index, len(padded) - 1)
    # frame i ends at sample i * HOP (causal): its center is i * HOP - size / 2
    return padded[index] * np.hanning(size)[None, :], (np.arange(count) * HOP - size / 2) / SR, (np.arange(count) * HOP) / SR


def hear(samples):
    short, times, ready = frames_of(samples, 1024)
    mag = np.abs(np.fft.rfft(short, axis=1))
    logmag = np.log1p(100 * mag)
    flux = np.maximum(0, np.diff(logmag, axis=0, prepend=logmag[:1])).sum(axis=1)
    rms = np.sqrt((short ** 2).mean(axis=1))

    long, _, _ = frames_of(samples, 4096)
    # long window: center is 1024 samples earlier than the short one's, readiness the same
    spec = np.abs(np.fft.rfft(long, axis=1))
    chroma, bass = peak_chroma(spec)
    pitch, strength = predominant(samples)
    return Heard(times, ready, flux, rms, chroma, bass, pitch, strength)


def peak_chroma(spec, size=4096):
    """Chroma from spectral peaks only, each at its interpolated frequency, so leakage between the wide low bins does
    not smear the bass: (chroma 70 Hz to 2.2 kHz, bass chroma 38 to 160 Hz)."""
    a, b, c = spec[:, :-2], spec[:, 1:-1], spec[:, 2:]
    peak = (b > a) & (b >= c) & (b > spec.max(axis=1, keepdims=True) * 10 ** (-50 / 20))
    den = a - 2 * b + c
    shift = np.where(np.abs(den) > 1e-12, 0.5 * (a - c) / np.where(den == 0, 1, den), 0)
    hz = (np.arange(1, spec.shape[1] - 1)[None, :] + shift) * SR / size
    pcs = np.round(69 + 12 * np.log2(np.maximum(hz, 1) / 440)).astype(int) % 12
    weight = np.where(peak, np.sqrt(b), 0)
    chroma = np.zeros((len(spec), 12))
    bass = np.zeros((len(spec), 12))
    full = peak & (hz > 70) & (hz < 2200)
    low = peak & (hz > 38) & (hz < 160)
    rows = np.repeat(np.arange(len(spec))[:, None], pcs.shape[1], axis=1)
    np.add.at(chroma, (rows[full], pcs[full]), weight[full])
    np.add.at(bass, (rows[low], pcs[low]), weight[low])
    return chroma, bass


def predominant(samples, frame=2048, fft=8192, harmonics=6, alpha=0.6):
    """The salience pitch of the lab (harmonic sum of spectral peaks), tracked causally: each frame keeps the last
    pitch unless another is clearly stronger."""
    win, _, _ = frames_of(samples, frame)
    # these frames end 2048 samples back from the 1024 frames' readiness: same readiness, earlier center
    mag = np.abs(np.fft.rfft(win, n=fft, axis=1))
    peaks = (mag == maximum_filter1d(mag, 3, axis=1)) & (mag > mag.max(axis=1, keepdims=True) * 10 ** (-40 / 20))
    p = maximum_filter1d(np.where(peaks, mag, 0.0), 3, axis=1)
    grid = np.arange(LOW_MIDI, HIGH_MIDI, 0.1)
    ghz = 440 * 2 ** ((grid - 69) / 12)
    sal = np.zeros((len(mag), len(grid)))
    for h in range(1, harmonics + 1):
        bins = np.round(h * ghz * fft / SR).astype(int)
        good = bins < p.shape[1]
        sal[:, good] += alpha ** (h - 1) * p[:, bins[good]]
    pitch = np.full(len(sal), np.nan)
    strength = np.zeros(len(sal))
    tops = sal.max(axis=1)
    # loudness so far: the 95th percentile of the last ten seconds of frame peaks, causal
    span = int(10 * SR / HOP)
    anchors = np.arange(0, len(tops), 20)
    levels = np.array([np.percentile(tops[max(0, j - span):j + 1], 95) for j in anchors]) + 1e-9
    loud = levels[np.arange(len(tops)) // 20]
    last = None
    for i in range(len(sal)):
        row = sal[i]
        best = int(np.argmax(row))
        if last is not None:
            lo = max(0, last - 3)
            near = lo + int(np.argmax(row[lo:last + 4]))
            if row[near] > 0.8 * row[best]:
                best = near
        top = row[best]
        strength[i] = top / loud[i]
        if strength[i] > VOICING:
            # refine within a semitone
            lo, hi = max(0, best - 5), min(len(grid), best + 6)
            local = row[lo:hi]
            value = (grid[lo:hi] * local).sum() / local.sum()
            # a strong second harmonic reads an octave high: the odd harmonics of the octave below give it away
            f = 440 * 2 ** ((value - 69) / 12)
            at = lambda x: p[i, int(round(x * fft / SR))] if x * fft / SR < p.shape[1] - 1 else 0.0
            odd = at(f * 0.5) + at(f * 1.5) + at(f * 2.5)
            if value - 12 >= LOW_MIDI and odd > ODD_SHARE * at(f):
                value -= 12
            pitch[i] = value
            last = best
        else:
            last = None
    return pitch, strength
