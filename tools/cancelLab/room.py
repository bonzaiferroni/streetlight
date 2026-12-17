"""Simulated captures: a backing played through a speaker, across a room and into the mic beside a performer, each part
known apart from the mix."""

from dataclasses import dataclass
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import butter, fftconvolve, resample_poly, sosfilt

DATA = Path(__file__).resolve().parents[2] / "data"
CLIPS = DATA / "listen" / "mir1k" / "MIR-1K" / "UndividedWavfile"
RATE = 16_000
SOUND_SPEED = 343.0


@dataclass
class Setup:
    """A speaker, a room and a mic. drive is how hard the speaker distorts, drift_ppm how far the mic's clock runs from
    the speaker's, moved_cm how far the mic moved since the calibration, and sway_cm how far it moves during the take."""
    name: str
    low_hz: float = 90.0
    drive: float = 0.3
    reverb_seconds: float = 0.35
    metres: float = 0.6
    drift_ppm: float = 0.0
    moved_cm: float = 0.0
    sway_cm: float = 0.0
    noise_db: float = -65.0


SETUPS = [
    Setup("still"),
    Setup("moved", moved_cm=10),
    Setup("drift", drift_ppm=40, moved_cm=10),
    Setup("sway", moved_cm=10, sway_cm=3),
    Setup("phone", low_hz=450, drive=0.8, metres=0.3, moved_cm=10),
]


@dataclass
class Capture:
    """What the mic heard, its parts, the reference the speaker was given, and the calibrated response."""
    mic: np.ndarray
    voice: np.ndarray
    bleed: np.ndarray
    reference: np.ndarray
    calibrated: np.ndarray
    lead_seconds: float


def level(samples):
    return np.sqrt(np.mean(samples ** 2) + 1e-20)


def images(setup, offset_cm):
    """The response of a shoebox room by the image method, the mic offset_cm along a fixed diagonal."""
    size = np.array([4.1, 3.3, 2.5])
    speaker = np.array([1.3, 1.1, 0.9])
    mic = speaker + setup.metres * np.array([0.8, 0.5, 0.33]) + offset_cm / 100 * np.array([0.6, -0.7, 0.39])
    # Sabine's absorption for the wanted decay
    volume, area = size.prod(), 2 * (size[0] * size[1] + size[1] * size[2] + size[0] * size[2])
    reflect = np.sqrt(max(0.05, 1 - min(0.95, 0.161 * volume / (area * setup.reverb_seconds))))
    length = int(setup.reverb_seconds * 1.2 * RATE)
    reach = (np.ceil(length / RATE * SOUND_SPEED / (2 * size))).astype(int)
    grids = np.meshgrid(*[np.arange(-r, r + 1) for r in reach], indexing="ij")
    cells = np.stack([g.ravel() for g in grids], 1)
    up = 4
    out = np.zeros(length * up)
    for flip in np.ndindex(2, 2, 2):
        flip = np.array(flip)
        where = (1 - 2 * flip) * speaker + 2 * cells * size
        distance = np.linalg.norm(where - mic, axis=1)
        bounces = np.abs(cells - flip).sum(1) + np.abs(cells).sum(1)
        at = np.round(distance / SOUND_SPEED * RATE * up).astype(int)
        keep = at < length * up
        np.add.at(out, at[keep], reflect ** bounces[keep] / np.maximum(distance[keep], 0.1))
    return resample_poly(out, 1, up) * up


def speaker_of(samples, setup):
    """The samples as the speaker sounds them: its low cut, an uneven soft clip that grows with drive, and the low cut
    again, since a speaker cannot sound the deep tones its own distortion makes."""
    cut = butter(2, setup.low_hz, "high", fs=RATE, output="sos")
    driven = sosfilt(cut, samples)
    if setup.drive <= 0:
        return sosfilt(cut, driven)
    peak = np.abs(samples).max()
    x = driven / peak * setup.drive
    return sosfilt(cut, np.tanh(x + 0.15 * x ** 2)) * peak / setup.drive


def distortion_of(setup):
    """The share of harmonics in a full-level 1 kHz tone through the speaker."""
    tone = np.sin(2 * np.pi * 1000 * np.arange(RATE) / RATE)
    bins = np.abs(np.fft.rfft(speaker_of(tone, setup)[RATE // 2:]))
    return np.sqrt((bins[1000:8000:500] ** 2).sum()) / bins[500]


def drifted(samples, ppm):
    """The samples read by a clock ppm fast, by windowed sinc interpolation."""
    if ppm == 0:
        return samples.copy()
    at = np.arange(len(samples)) * (1 + ppm * 1e-6)
    return sinc_read(samples, at)


def sinc_read(samples, at, half=16):
    base = np.floor(at).astype(int)
    frac = at - base
    padded = np.pad(samples, (half, half + 1))
    out = np.zeros(len(at))
    for k in range(-half + 1, half + 1):
        t = frac - k
        weight = np.sinc(t) * np.cos(np.pi * t / (2 * half + 1)) ** 2
        index = np.clip(base + k + half, 0, len(padded) - 1)
        out += padded[index] * weight
    return out


def across_room(played, setup, places=12):
    """What the mic hears of played, crossfading between the places it passes as it sways there and back."""
    if setup.sway_cm == 0:
        return fftconvolve(played, images(setup, setup.moved_cm))[: len(played)]
    at = np.linspace(0, places - 1, len(played))
    out = np.zeros(len(played))
    for place in range(places):
        offset = setup.moved_cm + setup.sway_cm * 0.5 * (1 - np.cos(2 * np.pi * place / (places - 1)))
        heard = fftconvolve(played, images(setup, offset))[: len(played)]
        out += heard * np.clip(1 - np.abs(at - place), 0, 1)
    return out


def calibrate(setup, response, rng):
    """The response a three-second sweep measures, distortion and noise included, as AcousticProfile does."""
    seconds = 3.0
    time = np.arange(int(seconds * RATE)) / RATE
    rate = np.log(7_900 / 20)
    sweep = 0.25 * np.sin(2 * np.pi * 20 * seconds / rate * (np.exp(time / seconds * rate) - 1))
    fade = np.minimum(1, np.minimum(np.arange(len(sweep)), np.arange(len(sweep))[::-1]) / (0.05 * RATE))
    sweep *= fade
    heard = fftconvolve(speaker_of(sweep, setup), response)
    heard += rng.normal(0, level(heard) * 10 ** ((setup.noise_db + 20) / 20), len(heard))
    size = 2 * len(heard)
    s, h = np.fft.rfft(sweep, size), np.fft.rfft(heard, size)
    power = np.abs(s) ** 2
    return np.fft.irfft(h * np.conj(s) / (power + 1e-3 * power.max()), size)[: len(response)]


def clip_names(count):
    names = sorted(p.stem for p in CLIPS.glob("*.wav"))
    return names[:: max(1, len(names) // count)][:count]


def capture_of(name, setup, bleed_db, seconds=30.0, lead_seconds=2.5, seed=0):
    """A capture of MIR-1K's clip name in setup, the bleed bleed_db over the voice. The voice is silent through the
    lead-in."""
    rng = np.random.default_rng(seed)
    audio, rate = sf.read(CLIPS / f"{name}.wav")
    assert rate == RATE
    audio = audio[: int(seconds * RATE)]
    backing, voice = audio[:, 0], audio[:, 1].copy()
    lead = int(lead_seconds * RATE)
    voice[:lead] = 0
    voice[lead: lead + 400] *= np.linspace(0, 1, 400)
    backing = backing / np.abs(backing).max() * 0.7

    calibrated = calibrate(setup, images(setup, 0.0), rng)
    bleed = drifted(across_room(speaker_of(backing, setup), setup), setup.drift_ppm)

    # scale the room rather than the voice, so levels hold across setups
    gain = level(voice[lead:]) * 10 ** (bleed_db / 20) / level(bleed)
    bleed, calibrated = bleed * gain, calibrated * gain
    noise = rng.normal(0, 10 ** (setup.noise_db / 20), len(voice))
    return Capture(voice + bleed + noise, voice, bleed, backing, calibrated, lead_seconds)
