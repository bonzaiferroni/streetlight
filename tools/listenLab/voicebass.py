"""Staging bass before voice: the bass line (loudest of E2 to G3 per half beat, a smooth path) taken out of the voice's
salience at its own pitch, half a semitone either side. On MIR-1K at 0 dB, with no beats labeled, half beats are fixed
0.25 s windows and no chord prior is used: does taking the bass out cost the sung notes anything?"""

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



def bass_path(w, jump=0.05):
    k = 16
    e = np.log(w[:, :k] / (w[:, :k].max(1, keepdims=True) + 1e-12) + 1e-3)
    cost = -jump * np.abs(np.arange(k)[:, None] - np.arange(k)[None, :])
    score = e[0].copy()
    back = np.zeros((len(e), k), int)
    for t in range(1, len(e)):
        m = score[:, None] + cost
        back[t] = m.argmax(0)
        score = m.max(0) + e[t]
    p = np.zeros(len(e), int)
    p[-1] = score.argmax()
    for t in range(len(e) - 1, 0, -1):
        p[t - 1] = back[t, p[t]]
    return 40 + p


def notes_of(times, sal, grid):
    p = sa.track(sal)
    along = sal[np.arange(len(p)), p]
    m = grid[p].astype(float)
    m[along < 0.7 * np.median(along)] = np.nan
    return me.segment(times, m, min_duration=0.1, jump=0.6)


def one(clip):
    sa.LOW_MIDI = 48.0
    ref_t, ref_m = mir1k.pitch(clip)
    ref = me.segment(ref_t, ref_m, min_duration=0.1, jump=0.6)
    samples = mir1k.mix(clip, 0)
    sp = features.Spectra(samples, 44100, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    _, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(sp.mag, 44100, 16384)), 0.8)
    edges = np.arange(0, len(samples) / 44100, 0.25)
    bass = bass_path(B.window_activations(act, sp.hop_seconds, edges))
    times, mag = sa.spectra(samples, 44100)
    sal = sa.salience(mag, 44100, harmonics=6, alpha=0.6)
    grid = sa.pitch_grid()
    plain = me.note_f(notes_of(times, sal, grid), ref, 0.05)[0]
    idx = np.clip(np.searchsorted(edges, times) - 1, 0, len(bass) - 1)
    sal[np.abs(grid[None, :] - bass[idx][:, None]) <= 0.5] = 0
    staged = me.note_f(notes_of(times, sal, grid), ref, 0.05)[0]
    return plain, staged


if __name__ == "__main__":
    clips = mir1k.clips()[::5]
    with mp.Pool(12) as pool:
        res = np.array(pool.map(one, clips))
    print(len(res), "clips at 0 dB: note F plain %.3f, bass taken out %.3f" % tuple(res.mean(0)))
