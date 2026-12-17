"""Scores the cancellation on the takes gather.html keeps.

takes.py [take name part]

Each response is fitted to the take, performer and all, and scored on the silent replay of the same output, where all
the mic holds is the bleed. Writes the cleaned take beside its recordings."""

import json
import sys

import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfiltfilt

import cancel as c
import room

TAKES = room.DATA / "cancel" / "takes"
RESPONSE_SECONDS = 0.4
EARLY_SECONDS = 0.005


def read(folder, name):
    return sf.read(folder / f"{name}.wav")[0]


def response_of(output, mic, start, count):
    """The response the sweep measured, from start on."""
    size = 2 * len(output)
    s, h = np.fft.rfft(output, size), np.fft.rfft(mic, size)
    power = np.abs(s) ** 2
    return np.fft.irfft(h * np.conj(s) / (power + 1e-4 * power.max()), size)[start: start + count]


def delay_of(output, mic, rate, lead_frames, reach_seconds=0.6):
    """The frames from output to mic, from the count-in alone. A browser may change its delay between recordings, so
    each is measured on its own."""
    band = butter(4, [1500, 8000], "band", fs=rate, output="sos")
    o, m = sosfiltfilt(band, output[:lead_frames]), sosfiltfilt(band, mic[: lead_frames + int(reach_seconds * rate)])
    size = 2 * len(m)
    corr = np.fft.irfft(np.fft.rfft(m, size) * np.conj(np.fft.rfft(o, size)), size)[: int(reach_seconds * rate)]
    return int(np.argmax(np.abs(corr)))


def dropouts_of(samples, shortest=64):
    """The starts of the stretches of exact silence in samples, which a live mic never gives."""
    edges = np.flatnonzero(np.diff(np.concatenate([[0], (samples == 0).astype(int), [0]])))
    return [start for start, end in zip(edges[::2], edges[1::2]) if end - start >= shortest]


def advanced(samples, frames):
    return np.concatenate([samples[frames:], np.zeros(frames)])


def power(samples):
    return np.mean(samples ** 2) + 1e-20


def db(ratio):
    return 10 * np.log10(max(ratio, 1e-3))


def score(folder):
    about = json.loads((folder / "take.json").read_text())
    rate, stages, size = int(about["sampleRate"]), about["stageStarts"], about["stageFrames"]
    lead_frames = int(about["leadSeconds"] * rate)
    mic, replay, output = (read(folder, n) for n in ("mic", "replay", "output"))
    noise = power(replay[: about["preFrames"]])

    # each recording moved onto the output's timeline, a little late so the response has room before its peak
    early = int(EARLY_SECONDS * rate)
    delays = [delay_of(output, m, rate, lead_frames) for m in (mic, replay)]
    mic, replay = (advanced(m, max(0, d - early)) for m, d in zip((mic, replay), delays))
    sweep = [read(folder, n) for n in ("sweep-output", "sweep-mic")]
    sweep_delay = about.get("sweepLatencyFrames", about["latencyFrames"])
    prior = response_of(*sweep, max(0, sweep_delay - early), int(RESPONSE_SECONDS * rate))

    click = c.fit(mic, output, prior, rate, until=about["leadSeconds"])
    take, moved = c.fit_tracking(mic, output, prior, rate, about["leadSeconds"])
    fits = {"nothing": np.zeros(1), "sweep": prior, "click fit": click, "take fit": take}
    ms = [f"{1000 * d / rate:.1f}" for d in (sweep_delay, *delays)]
    print(f"\n{folder.name}  {about['notes']}\n  delay in ms: sweep {ms[0]}, take {ms[1]}, replay {ms[2]}; "
          f"room noise {about['noiseDb']:.0f} dB")
    for name, samples in (("take", mic), ("replay", replay)):
        lost = dropouts_of(samples[: -max(delays)])
        if lost:
            print(f"  the {name}'s mic dropped out at " + ", ".join(f"{s / rate:.1f} s" for s in lost) + ", which spoils its scores")
    print(f"  {'':<12}{'left over the noise, dB':<30}{'cut with the noise taken out, dB':<30}")
    print(f"  {'':<12}" + f"{'click':>8}{'layer 1':>9}{'layer 2':>9}    " * 2)
    for name, h in fits.items():
        # each recording wobbles in its own way, so the replay is tracked afresh
        left = replay - c.predict(output if name in ("nothing", "sweep") else c.track(replay, output, h, rate), h)
        parts = [slice(s, s + size - max(delays)) for s in stages]
        over = [db(power(left[p]) / noise) for p in parts]
        cuts = [db((power(replay[p]) - noise) / max(power(left[p]) - noise, 0.02 * noise)) for p in parts]
        print(f"  {name:<12}" + "".join(f"{v:>{w}.1f}" for v, w in zip(over, (8, 9, 9))) + "    "
              + "".join(f"{v:>{w}.1f}" for v, w in zip(cuts, (8, 9, 9))))
        if name != "nothing":
            clean = mic - c.predict({"click fit": c.track(mic, output, h, rate), "take fit": moved}.get(name, output), h)
            sf.write(folder / f"clean-{name.replace(' ', '-')}.wav", clean, rate, subtype="FLOAT")


if __name__ == "__main__":
    part = sys.argv[1] if len(sys.argv) > 1 else ""
    for folder in sorted(TAKES.iterdir()):
        if part in folder.name and (folder / "take.json").exists():
            score(folder)
