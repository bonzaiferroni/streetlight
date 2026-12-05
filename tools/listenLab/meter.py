"""Meter: GuitarSet comp clips re-spliced into 3/4 by dropping beat 4 of every bar, against a 4/4 control spliced at
every beat the same way, so a splice marks no bar. Scores cues for 3 against 4 beats a bar."""

import multiprocessing as mp
import os
import sys

import numpy as np

import baseline as b
import beats as bt
import chordkey as ck
import features
import guitarset
import nnls as nn

CROSSFADE = 0.01
NOTES = np.arange(nn.NOTE_LOW, nn.NOTE_HIGH + 1)


def splice(samples, rate, beats, keep):
    """Audio of the beats whose position is in keep, joined with crossfades, and their new start times and positions."""
    fade = int(CROSSFADE * rate)
    times = [x["time"] for x in beats] + [len(samples) / rate]
    out = np.zeros(0, np.float32)
    starts, positions = [], []
    ramp = np.linspace(0, 1, fade, dtype=np.float32)
    for i, x in enumerate(beats):
        if x["position"] not in keep:
            continue
        seg = samples[int(times[i] * rate): int(times[i + 1] * rate) + fade].copy()
        if len(seg) <= 2 * fade:
            continue
        if len(out) >= fade:
            out[-fade:] = out[-fade:] * (1 - ramp) + seg[:fade] * ramp
            starts.append((len(out) - fade) / rate)
            out = np.concatenate([out, seg[fade:]])
        else:
            starts.append(len(out) / rate)
            out = np.concatenate([out, seg])
        positions.append(x["position"])
    return out, np.array(starts), np.array(positions)


def features_of(samples, rate):
    hann = features.Spectra(samples, rate, 2048, 480, 4096, "hann")
    log_mag = np.log1p(100 * hann.mag)
    flux = np.concatenate([[0.0], np.maximum(np.diff(log_mag, axis=0), 0).sum(axis=1)])
    s = features.Spectra(samples, rate, 8192, 2048, 16384, "hann", min_hz=20, max_hz=20000)
    _, act = nn.nnls_notes(nn.whiten(nn.log_spectrum(s.mag, rate, 16384)), 0.8)
    return dict(flux=flux, hop=hann.hop_seconds, chroma=ck.frame_chroma(NOTES, act), chroma_hop=s.hop_seconds)


def compute(item):
    track, label = item
    path = os.path.join(features.FEATURES, track + ".meter.npz")
    if os.path.exists(path):
        return
    samples = guitarset.audio(track)
    out = {}
    for meter, keep in ((4, (1, 2, 3, 4)), (3, (1, 2, 3))):
        audio, starts, positions = splice(samples, label["rate"], label["beats"], keep)
        f = features_of(audio, label["rate"])
        for k, v in f.items():
            out[f"m{meter}_{k}"] = v
        out[f"m{meter}_beats"] = starts
        out[f"m{meter}_positions"] = positions
    np.savez(path, **out)


if __name__ == "__main__":
    items = [(t, l) for t, l in guitarset.tracks() if l["style"] == "comp"]
    with mp.Pool(16) as pool:
        for i, _ in enumerate(pool.imap_unordered(compute, items)):
            if i % 45 == 0:
                print(i, file=sys.stderr, flush=True)


def cues(m, meter, beat_times=None):
    """Evidence for 3 against 4 beats a bar from one spliced version: positive favors 3."""
    flux, hop = m[f"m{meter}_flux"], float(m[f"m{meter}_hop"])
    chroma, chroma_hop = m[f"m{meter}_chroma"], float(m[f"m{meter}_chroma_hop"])
    beat_times = m[f"m{meter}_beats"] if beat_times is None else beat_times
    period = np.median(np.diff(beat_times))
    tau = period / hop
    strengths = flux - flux.mean()
    acf = lambda lag: b.correlation_at(strengths, lag) / (b.correlation_at(strengths, 0) or 1)
    onset = (acf(3 * tau) + acf(6 * tau)) - (acf(4 * tau) + acf(8 * tau))
    centered = np.maximum(0, beat_times - period / 2)
    beat_chroma = b.unit_rows(bt.beat_sync(chroma, chroma_hop, centered))
    change = bt.chord_change(beat_chroma)

    def contrast(meter_):
        s = np.array([change[p::meter_].mean() for p in range(meter_)])
        return s.max() - (s.sum() - s.max()) / (meter_ - 1)

    def similarity(lag):
        return float((beat_chroma[lag:] * beat_chroma[:-lag]).sum(axis=1).mean())

    return dict(onset=onset, change=contrast(3) - contrast(4),
                similarity=(similarity(3) + similarity(6)) - (similarity(4) + similarity(8)))
