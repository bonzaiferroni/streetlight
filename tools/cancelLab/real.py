"""Cleans a real recording of a known backing.

real.py <backing.wav> <mic.wav> [lead seconds]

The backing must sound alone for the lead seconds, 2.5 by default. Writes the cleaned takes to data/cancel/real/<mic>/.
For a recording of the backing alone, the printed cut is the bleed removed; with a performer, read only the lead-in's."""

import sys
from math import gcd
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import resample_poly

import cancel as c
import room

RESPONSE_SECONDS = 0.4
EARLY_SECONDS = 0.005


def read(path, rate=None):
    audio, own = sf.read(path, always_2d=True)
    mono = audio.mean(1)
    if rate is None or rate == own:
        return mono, own
    g = gcd(rate, own)
    return resample_poly(mono, rate // g, own // g), rate


def aligned(mic, backing, rate, seconds):
    """The backing laid on the mic's timeline, a few milliseconds early so the response has room before its peak, with
    the frame it starts at."""
    head = backing[: int(max(seconds, 5) * rate)]
    size = 1 << int(np.ceil(np.log2(len(mic) + len(head))))
    cross = np.fft.rfft(mic, size) * np.conj(np.fft.rfft(head, size))
    # phase alone, so a tonal backing still gives one sharp peak
    corr = np.fft.irfft(cross / (np.abs(cross) + 1e-3 * np.abs(cross).max()), size)
    start = int(np.argmax(np.abs(corr[: len(mic)]))) - int(EARLY_SECONDS * rate)
    start = max(start, 0)
    out = np.zeros(len(mic))
    part = backing[: len(mic) - start]
    out[start: start + len(part)] = part
    return out, start


def main():
    backing_path, mic_path = sys.argv[1], sys.argv[2]
    lead = float(sys.argv[3]) if len(sys.argv) > 3 else 2.5
    mic, rate = read(mic_path)
    backing, _ = read(backing_path, rate)
    reference, start = aligned(mic, backing, rate, lead)
    mic, reference = mic[start:], reference[start:]

    # no calibration: a decaying envelope says only where the response may have energy
    taps = np.arange(int(RESPONSE_SECONDS * rate)) / rate
    prior = 10 ** (-3 * taps / 0.35) * room.level(mic[: int(lead * rate)]) / room.level(reference[: int(lead * rate)])
    prior *= np.where(np.arange(len(taps)) % 2, -1, 1) * 0.1

    h, warped, ppm = c.fit_drifting(mic, reference, prior, rate, lead, trust=10.0)
    bleed = c.predict(warped, h)
    clean = mic - bleed
    outs = {
        "clean": clean,
        "light-mask": c.mask(clean, bleed, rate, lead, 1.0, -8),
        "firm-mask": c.mask(clean, bleed, rate, lead, 3.0, -30),
    }
    folder = room.DATA / "cancel" / "real" / Path(mic_path).stem
    folder.mkdir(parents=True, exist_ok=True)
    print(f"backing starts {start / rate:.3f} s in, drift {ppm:.1f} ppm")
    part = slice(int(0.2 * rate), int(lead * rate))
    for name, samples in outs.items():
        cut = 20 * np.log10(room.level(mic[part]) / room.level(samples[part]))
        whole = 20 * np.log10(room.level(mic) / room.level(samples))
        print(f"{name:<12} lead-in cut {cut:5.1f} dB, whole {whole:5.1f} dB")
        sf.write(folder / f"{name}.wav", samples / max(1, np.abs(samples).max()), rate)
    print(folder)


if __name__ == "__main__":
    main()
