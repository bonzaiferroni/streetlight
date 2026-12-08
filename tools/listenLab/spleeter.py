"""Spleeter's two stems (vocals, accompaniment) through the sherpa-onnx ONNX export, as a light stand-in for HTDemucs:
the vocal and accompaniment magnitudes on Spleeter's own frames (4096 Hann, hop 1024, 44.1 kHz, the lowest 1024 bins).

    python spleeter.py name=path ...     # times each recording
"""

import os
import sys
import time

import numpy as np
import onnxruntime as ort

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
MODELS = os.environ.get("ONNX_MODELS", os.path.expanduser("~/models/onnx"))
RATE = 44100
N_FFT, HOP, BINS, SPLIT = 4096, 1024, 1024, 512
_sessions = {}


FOUR = ("vocals", "drums", "bass", "other")


def session(stem, int8=False, threads=1, four=False):
    key = (stem, int8, threads, four)
    if key not in _sessions:
        o = ort.SessionOptions()
        o.intra_op_num_threads = threads
        o.inter_op_num_threads = 1
        name = (f"spleeter-4stems/{stem}.onnx" if four else
                f"sherpa-onnx-spleeter-2stems{'-int8' if int8 else ''}/{stem}{'.int8' if int8 else ''}.onnx")
        _sessions[key] = ort.InferenceSession(os.path.join(MODELS, name), o, providers=["CPUExecutionProvider"])
    return _sessions[key]


def magnitude(samples):
    pad = N_FFT // 2
    x = np.pad(samples.astype(np.float32), (pad, pad))
    frames = 1 + (len(x) - N_FFT) // HOP
    idx = np.arange(N_FFT)[None, :] + HOP * np.arange(frames)[:, None]
    return np.abs(np.fft.rfft(x[idx] * np.hanning(N_FFT).astype(np.float32), axis=1))[:, :BINS].astype(np.float32)


def stems(samples, rate=RATE, int8=False, threads=1, which=("vocals", "accompaniment"), four=False):
    """{stem: magnitude (frames, 1024)} of mono [samples] at 44.1 kHz, and {step: seconds}. [four] reads the 4-stem
    model (vocals, drums, bass, other: `FOUR`) in place of the 2-stem one."""
    which = FOUR if four and which == ("vocals", "accompaniment") else which
    assert rate == RATE
    t = time.time()
    mag = magnitude(samples)
    times = {"stft": time.time() - t}
    n = len(mag)
    splits = -(-n // SPLIT)
    x = np.zeros((splits * SPLIT, BINS), np.float32)
    x[:n] = mag
    x = np.stack([x, x]).reshape(2, splits, SPLIT, BINS)
    out = {}
    for stem in which:
        t = time.time()
        run = session(stem, int8, threads, four).run
        # a few splits at a time: a whole long song at once runs the U-Net out of memory
        y = np.concatenate([run(None, {"x": x[:, i:i + 4]})[0] for i in range(0, splits, 4)], axis=1)
        times[stem] = time.time() - t
        out[stem] = y.reshape(2, -1, BINS)[0, :n]
    return out, mag, times


if __name__ == "__main__":
    import soundfile as sf
    for arg in sys.argv[1:]:
        name, src = arg.split("=", 1)
        x, r = sf.read(src)
        for int8 in (False, True):
            for threads in (1, 4):
                _, _, times = stems(x, r, int8, threads)
                print(f"{name} int8 {int8} threads {threads}: " + ", ".join(f"{k} {v:.1f} s" for k, v in times.items())
                      + f" for {len(x) / r:.0f} s", flush=True)


def separated(samples, rate=RATE, int8=False, threads=1, four=False):
    """{stem: mono samples} of [samples]: each stem's share of the mix by the ratio mask of the two estimates, applied
    to the mix's own spectrum and inverted (Spleeter's 11 kHz ceiling stands)."""
    st, _, _ = stems(samples, rate, int8, threads, four=four)
    pad = N_FFT // 2
    x = np.pad(samples.astype(np.float32), (pad, pad))
    frames = len(st["vocals"])
    idx = np.arange(N_FFT)[None, :] + HOP * np.arange(frames)[:, None]
    window = np.hanning(N_FFT).astype(np.float32)
    spec = np.fft.rfft(x[idx] * window, axis=1)
    power = {k: v.astype(np.float64) ** 2 for k, v in st.items()}
    total = sum(power.values()) + 1e-10
    out = {}
    norm = np.zeros(len(x))
    for f in range(frames):
        norm[f * HOP:f * HOP + N_FFT] += window ** 2
    for k in st:
        s = np.zeros_like(spec)
        s[:, :BINS] = spec[:, :BINS] * (power[k] / total)
        y = np.zeros(len(x))
        chunks = np.fft.irfft(s, n=N_FFT, axis=1) * window
        for f in range(frames):
            y[f * HOP:f * HOP + N_FFT] += chunks[f]
        out[k] = (y / np.maximum(norm, 1e-6))[pad:pad + len(samples)].astype(np.float32)
    return out
