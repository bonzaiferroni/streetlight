"""Staging bass before voice by its harmonics: during each bass note, the spectral peaks at its first harmonics are
scaled down before the voice's salience is read, so a bass's octave no longer passes for a sung note while a voice
on the same pitch keeps its own harmonics above. MIR-1K at 0 dB (fixed 0.25 s windows, no chord prior) for the cost
to the singing; the capture for how much of the bass leaves the melody."""

import multiprocessing as mp
import os

os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np

import bassline as B
import features
import melody as me
import mir1k
import nnls as nn
import salience as sa
import voicebass as vb

SETTINGS = [None, (8, 0.5, 48), (8, 0.2, 48), (4, 0.2, 48)]


def quieted(mag, rate, times, edges, bass, harmonics, keep, below=999, fft=8192):
    out = mag.copy()
    idx = np.clip(np.searchsorted(edges, times) - 1, 0, len(bass) - 1)
    hz = 440 * 2 ** ((bass[idx] - 69) / 12)
    for h in range(1, harmonics + 1):
        centre = np.round(h * hz * fft / rate).astype(int)
        for off in (-1, 0, 1):
            bins = np.clip(centre + off, 0, mag.shape[1] - 1)
            rows = np.flatnonzero(bass[idx] < below)
            out[rows, bins[rows]] *= keep
    return out


def melody_notes(mag, rate, times):
    sal = sa.salience(mag, rate, harmonics=6, alpha=0.6)
    p = sa.track(sal)
    along = sal[np.arange(len(p)), p]
    m = sa.pitch_grid()[p].astype(float)
    m[along < 0.7 * np.median(along)] = np.nan
    return me.segment(times, m, min_duration=0.1, jump=0.6)


def bass_of(samples, edges):
    sp = features.Spectra(samples, 44100, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    _, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(sp.mag, 44100, 16384)), 0.8)
    return vb.bass_path(B.window_activations(act, sp.hop_seconds, edges))


def one(clip):
    sa.LOW_MIDI = 48.0
    ref_t, ref_m = mir1k.pitch(clip)
    ref = me.segment(ref_t, ref_m, min_duration=0.1, jump=0.6)
    samples = mir1k.mix(clip, 0)
    edges = np.arange(0, len(samples) / 44100, 0.25)
    bass = bass_of(samples, edges)
    times, mag = sa.spectra(samples, 44100)
    out = {}
    for s in SETTINGS:
        m = mag if s is None else quieted(mag, 44100, times, edges, bass, *s)
        out[s] = me.note_f(melody_notes(m, 44100, times), ref, 0.05)[0]
    return out


if __name__ == "__main__":
    clips = mir1k.clips()[::5]
    with mp.Pool(12) as pool:
        res = pool.map(one, clips)
    for s in SETTINGS:
        print(f"{'none' if s is None else f'{s[0]} harmonics kept at {s[1]} below {s[2]}':32s} note F {np.mean([r[s] for r in res]):.3f}")
