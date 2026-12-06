"""Tone instruments: the performer's voice and guitar, and the band's drums, bass, keys and harmony voice.

Each instrument renders one note into a buffer at a start sample; the caller sums them."""
import numpy as np
from scipy.signal import butter, fftconvolve, lfilter, sosfilt

SR = 22050


def hz_of(midi):
    return 440.0 * 2 ** ((np.asarray(midi, dtype=float) - 69) / 12)


def add(buffer, start_seconds, samples):
    start = int(round(start_seconds * SR))
    if start < 0:
        samples = samples[-start:]
        start = 0
    end = min(len(buffer), start + len(samples))
    if end > start:
        buffer[start:end] += samples[:end - start]


FORMANTS = {"ah": [(700, 1.0, 110), (1220, 0.5, 120), (2600, 0.25, 160)],
            "oo": [(320, 1.0, 80), (870, 0.35, 100), (2240, 0.1, 140)],
            "ee": [(290, 1.0, 70), (2250, 0.45, 120), (2900, 0.3, 160)]}


def formant_gain(hz, vowel):
    gain = np.zeros_like(hz) + 0.02
    for center, amp, width in FORMANTS[vowel]:
        gain += amp / (1 + ((hz - center) / width) ** 2)
    return gain


def voice(midi, seconds, velocity=1.0, vowel="ah", scoop=True, vibrato=True, seed=0, attack=0.03):
    """A sung note: harmonics shaped by formants, a scoop up to pitch, vibrato after the onset, breath."""
    rng = np.random.default_rng(seed)
    n = int(seconds * SR)
    t = np.arange(n) / SR
    cents = np.zeros(n)
    if scoop:
        cents += -45 * np.exp(-t / 0.04)
    if vibrato:
        depth = 28 * np.clip((t - 0.25) / 0.3, 0, 1)
        cents += depth * np.sin(2 * np.pi * 5.4 * t + rng.uniform(0, 6))
    cents += np.cumsum(rng.normal(0, 0.4, n)) * 0.05
    f0 = hz_of(midi) * 2 ** (cents / 1200)
    phase = 2 * np.pi * np.cumsum(f0) / SR
    out = np.zeros(n)
    base = float(hz_of(midi))
    for h in range(1, 16):
        if base * h > SR / 2 - 500:
            break
        out += formant_gain(np.array(base * h), vowel) / h ** 0.6 * np.sin(h * phase)
    breath = lfilter(*butter(2, [1500 / (SR / 2), 5000 / (SR / 2)], "band"), rng.normal(0, 1, n)) * 0.04
    rise = np.clip(t / attack, 0, 1)
    release = np.clip((seconds - t) / 0.05, 0, 1)
    return (out + breath) * rise * release * velocity * 0.25


def pluck(midi, seconds, velocity=1.0, brightness=1.0, decay=1.2):
    """A plucked string: harmonics that fade faster the higher they are, and a click of noise."""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    base = float(hz_of(midi))
    out = np.zeros(n)
    for h in range(1, 12):
        hz = base * h * (1 + 0.0004 * h * h)
        if hz > SR / 2 - 500:
            break
        out += (brightness ** (h - 1)) / h * np.exp(-t * h / decay) * np.sin(2 * np.pi * hz * t + h)
    click = np.random.default_rng(midi).normal(0, 1, n) * np.exp(-t / 0.004) * 0.3
    release = np.clip((seconds - t) / 0.03, 0, 1)
    return (out + click) * np.clip(t / 0.002, 0, 1) * release * velocity * 0.2


def strum(buffer, start, midis, seconds, velocity=1.0, down=True, spread=0.012):
    order = midis if down else midis[::-1]
    for i, midi in enumerate(order):
        add(buffer, start + i * spread, pluck(midi, seconds, velocity * (0.8 + 0.2 * (i == 0)), 0.75, 1.6))


def bass(midi, seconds, velocity=1.0):
    """A bass guitar: round fundamental, a little growl, a firm attack."""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    hz = float(hz_of(midi))
    out = np.sin(2 * np.pi * hz * t) + 0.5 * np.sin(4 * np.pi * hz * t) + 0.2 * np.sin(6 * np.pi * hz * t)
    out += 0.1 * np.sin(8 * np.pi * hz * t) * np.exp(-t / 0.08)
    envelope = np.clip(t / 0.006, 0, 1) * (0.6 + 0.4 * np.exp(-t / 0.15)) * np.exp(-t / 2.5)
    return out * envelope * np.clip((seconds - t) / 0.03, 0, 1) * velocity * 0.32


def keys(midi, seconds, velocity=1.0, soft=False):
    """An electric piano voice, or with [soft] a slow pad."""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    hz = float(hz_of(midi))
    if soft:
        out = sum(np.sin(2 * np.pi * hz * h * (1 + d) * t) / h ** 1.3 for h in range(1, 7) for d in (-0.003, 0.003))
        envelope = np.clip(t / 0.18, 0, 1) * np.clip((seconds - t) / 0.25, 0, 1)
        return out * envelope * velocity * 0.05
    out = np.sin(2 * np.pi * hz * t) + 0.3 * np.sin(2 * np.pi * hz * 2 * t) * np.exp(-t / 0.3)
    out += 0.15 * np.sin(2 * np.pi * hz * 7 * t) * np.exp(-t / 0.03)
    envelope = np.clip(t / 0.004, 0, 1) * np.exp(-t / 1.4) * np.clip((seconds - t) / 0.08, 0, 1)
    return out * envelope * velocity * 0.09


_noise = np.random.default_rng(7).normal(0, 1, SR * 2)


def drum(kind, velocity=1.0):
    t = np.arange(int(0.6 * SR)) / SR
    if kind == "kick":
        hz = 48 + 110 * np.exp(-t / 0.03)
        out = np.sin(2 * np.pi * np.cumsum(hz) / SR) * np.exp(-t / 0.18) + _noise[:len(t)] * np.exp(-t / 0.003) * 0.3
        gain = 0.55
    elif kind == "snare":
        body = np.sin(2 * np.pi * 185 * t) * np.exp(-t / 0.05)
        wires = sosfilt(butter(2, [1500 / (SR / 2), 8000 / (SR / 2)], "band", output="sos"), _noise[:len(t)])
        out = body * 0.6 + wires * np.exp(-t / 0.12) * 1.4
        gain = 0.32
    elif kind == "rim":
        out = np.sin(2 * np.pi * 900 * t) * np.exp(-t / 0.012) + _noise[:len(t)] * np.exp(-t / 0.004) * 0.3
        gain = 0.2
    elif kind in ("hat", "open"):
        hiss = sosfilt(butter(4, 7000 / (SR / 2), "high", output="sos"), _noise[SR // 2:SR // 2 + len(t)])
        out = hiss * np.exp(-t / (0.03 if kind == "hat" else 0.25))
        gain = 0.22
    elif kind == "crash":
        t = np.arange(int(1.8 * SR)) / SR
        hiss = sosfilt(butter(2, 4000 / (SR / 2), "high", output="sos"), np.resize(_noise, len(t)))
        out = hiss * np.exp(-t / 0.7)
        gain = 0.22
    elif kind == "tom":
        hz = 95 + 40 * np.exp(-t / 0.05)
        out = np.sin(2 * np.pi * np.cumsum(hz) / SR) * np.exp(-t / 0.22)
        gain = 0.4
    elif kind == "click":
        out = np.sin(2 * np.pi * 1600 * t) * np.exp(-t / 0.01)
        gain = 0.25
    else:
        raise ValueError(kind)
    return out * gain * velocity


def room(samples, noise_db=-50, seed=3):
    """A mic in a room: a short reverb tail and a floor of noise."""
    rng = np.random.default_rng(seed)
    tail = rng.normal(0, 1, int(0.35 * SR)) * np.exp(-np.arange(int(0.35 * SR)) / SR / 0.09) * 0.02
    tail[0] = 1.0
    wet = fftconvolve(samples, tail)[:len(samples)]
    return wet + rng.normal(0, 10 ** (noise_db / 20), len(samples))
