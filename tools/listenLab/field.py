"""The whole chain on one captured clip with no labels: key, tempo and meter, beats and downbeats, sections by
self-similarity, and a chord per bar of each section, printed for a person to check against the song.

    python field.py "../../data/listen/captured/<clip>.ogx"
"""

import subprocess
import sys

import numpy as np

import beats as bt
import chordlab as cl
import jointmeter as jm
import keylab
import songsim as ss

RATE = 44100
NAMES = ['C', 'C#', 'D', 'Eb', 'E', 'F', 'F#', 'G', 'Ab', 'A', 'Bb', 'B']


def load(path):
    raw = subprocess.run(["ffmpeg", "-v", "quiet", "-i", path, "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32).copy()


def key_name(k):
    return f"{NAMES[k // 2]} {'minor' if k % 2 else 'major'}"


def clock(seconds):
    return f"{int(seconds // 60)}:{seconds % 60:04.1f}"


def main(path):
    samples = load(path)
    f = ss.analyze(samples, RATE)
    lp = keylab.log_probs(f["clip_chroma"])
    p = np.exp(lp - lp.max())
    p /= p.sum()
    print("key:", ", ".join(f"{key_name(k)} {p[k]:.2f}" for k in np.argsort(-p)[:3]))

    hann = ss.features.Spectra(samples, RATE, 2048, 480, 4096, "hann")
    flux = np.concatenate([[0.0], np.maximum(np.diff(np.log1p(100 * hann.mag), axis=0), 0).sum(axis=1)])
    gs = jm.guesses(flux, hann.hop_seconds)
    print("tempo/meter:", ", ".join(f"{bpm:.0f} in {m} {w:.2f}" for (bpm, m), w in gs[:5]))
    print(f"meter 4: {jm.meter_certainty(gs, 4):.2f}  meter 3: {jm.meter_certainty(gs, 3):.2f}")

    beats = f["beats"]
    period = np.diff(beats)
    print(f"beats: {len(beats)}, median {60 / np.median(period):.1f} bpm, spread (10-90%) "
          f"{60 / np.percentile(period, 90):.1f}-{60 / np.percentile(period, 10):.1f} bpm")
    windows = np.array_split(beats, 6)
    print("local tempo by sixth:", " ".join(f"{60 / np.median(np.diff(w)):.1f}" for w in windows if len(w) > 2))

    meter = gs[0][0][1]
    s = ss.features.Spectra(samples, RATE, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    _, act = ss.nn.nnls_notes(ss.nn.whiten(ss.nn.log_spectrum(s.mag, RATE, 16384)), 0.8)
    downs, scores = bt.downbeats(beats, cl.frame_chroma(act), s.hop_seconds, meter)
    phase = int(np.argmax(scores))
    print("downbeat phase scores:", np.round(scores, 3), "phase", phase)

    peaks, letters = ss.find_sections(f, 3)
    merged, mletters = ss.merge_runs(peaks, letters)
    # a pushed chord change sets off the novelty a beat or two early: boundaries go to the next bar line
    snapped = sorted({phase + int(np.ceil((p - phase) / meter)) * meter for p in merged} - {0})
    chords = ss.chart(f, snapped, mletters[:len(snapped) + 1], pool=False)
    edges = [0] + snapped + [len(beats)]
    print("\nsections, a bar per cell, beats of a bar joined by /:")
    for a, e, letter in zip(edges[:-1], edges[1:], mletters):
        end = beats[e] if e < len(beats) else f["duration"]
        bars = ["/".join(dict.fromkeys(cl.chord_name(c) for c in chords[q:min(q + meter, e)]))
                for q in range(a, e, meter)]
        print(f"  {letter}  {clock(beats[a])}-{clock(end)}")
        for r in range(0, len(bars), 8):
            print("     " + " ".join(f"{x:8}" for x in bars[r:r + 8]))


if __name__ == "__main__":
    main(sys.argv[1])
