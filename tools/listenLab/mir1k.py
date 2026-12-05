"""MIR-1K (Hsu & Jang 2010): 1000 clips of Chinese karaoke singing at 16 kHz, accompaniment on the left channel and
voice on the right, with the voice's pitch in semitones every 20 ms (first frame centered at 20 ms, 0 unvoiced). Mixed
here at a chosen voice-to-accompaniment ratio and resampled to 44.1 kHz for the analyzer's frame sizes."""

import os

import numpy as np
import soundfile as sf
from scipy.signal import resample_poly

DATA = os.environ.get("MIR1K_DATA", os.path.join(os.path.dirname(__file__), "../../data/listen/mir1k/MIR-1K"))
RATE = 44100


def clips():
    return sorted(f[:-4] for f in os.listdir(os.path.join(DATA, "Wavfile")) if f.endswith(".wav"))


def mix(clip, ratio_db):
    """Voice over accompaniment at ratio_db (None for the voice alone), at 44.1 kHz."""
    stereo, rate = sf.read(os.path.join(DATA, "Wavfile", clip + ".wav"), dtype="float32")
    accompaniment, voice = stereo[:, 0], stereo[:, 1]
    if ratio_db is None:
        out = voice
    else:
        va, aa = np.sqrt((voice ** 2).mean()) or 1, np.sqrt((accompaniment ** 2).mean()) or 1
        out = voice + accompaniment * (va / aa) * 10 ** (-ratio_db / 20)
    out = resample_poly(out, 441, 160).astype(np.float32)
    return out / (np.abs(out).max() or 1) * 0.5


def pitch(clip):
    """(times, midi or NaN)."""
    with open(os.path.join(DATA, "PitchLabel", clip + ".pv")) as f:
        values = np.array([float(line) for line in f if line.strip()])
    times = 0.02 + 0.02 * np.arange(len(values))
    return times, np.where(values > 0, values, np.nan)
