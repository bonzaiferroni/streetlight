"""Scores each method over MIR-1K clips in the simulated setups, and writes the audio of one clip to listen to.

run.py [clip count] [bleed dB over the voice ...]"""

import sys
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import resample_poly

import cancel as c
import room

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "listenLab"))
import melody  # noqa: E402

OUT = room.DATA / "cancel"


def db(ratio):
    return 10 * np.log10(max(ratio, 1e-12))


def methods(cap):
    """Each method's output and the seconds it took, by name."""
    mic, ref, prior, rate = cap.mic, cap.reference, cap.calibrated, room.RATE
    out = {"none": (mic, 0.0)}

    def add(name, work):
        start = time.perf_counter()
        samples = work()
        out[name] = (samples, time.perf_counter() - start)

    add("calibrated", lambda: mic - c.predict(ref, prior))
    add("adapt slow", lambda: mic - c.adaptive(mic, ref, prior, 0.02))
    add("adapt fast", lambda: mic - c.adaptive(mic, ref, prior, 0.2))
    add("lead-in fit", lambda: mic - c.predict(ref, c.fit(mic, ref, prior, rate, until=cap.lead_seconds)))
    add("take fit, flat", lambda: mic - c.predict(ref, c.fit(mic, ref, prior, rate, weighted=False)))
    add("take fit", lambda: mic - c.predict(ref, c.fit(mic, ref, prior, rate)))
    kept = {}

    def drifting():
        h, warped, ppm = c.fit_drifting(mic, ref, prior, rate, cap.lead_seconds)
        kept["bleed"], kept["ppm"] = c.predict(warped, h), ppm
        return mic - kept["bleed"]

    add("take fit+drift", drifting)
    clean = out["take fit+drift"][0]
    add("+ light mask", lambda: c.mask(clean, kept["bleed"], rate, cap.lead_seconds, 1.0, -8))
    add("+ firm mask", lambda: c.mask(clean, kept["bleed"], rate, cap.lead_seconds, 3.0, -30))
    return out, kept["ppm"]


def notes_of(samples, gate=None):
    """The pitch the app's YIN reads in each frame, quiet frames left out, and the gate's level."""
    times, hertz, _, rms = melody.yin(resample_poly(samples, 3, 1), 48_000)
    gate = 0.2 * np.percentile(rms, 95) if gate is None else gate
    midi = np.where(rms > gate, melody.to_midi(hertz), np.nan)
    return times, midi


def score(args):
    name, setup, bleed_db, keep = args
    cap = room.capture_of(name, setup, bleed_db)
    lead = int(cap.lead_seconds * room.RATE)
    outs, ppm = methods(cap)
    _, truth = notes_of(cap.voice)
    rows = {}
    for method, (samples, seconds) in outs.items():
        error = samples - cap.voice
        _, midi = notes_of(samples)
        frames = melody.frame_scores(midi, truth)
        rows[method] = dict(
            lead=db(np.mean(cap.bleed[:lead] ** 2) / np.mean(error[:lead] ** 2)),
            cut=db(np.mean(cap.bleed[lead:] ** 2) / np.mean(error[lead:] ** 2)),
            pitch=frames["rpa"], false=frames["false_alarm"], seconds=seconds)
        if keep:
            folder = OUT / f"{setup.name}{bleed_db:+.0f}dB"
            folder.mkdir(parents=True, exist_ok=True)
            file = method.replace("+ ", "").replace(" ", "-").replace(",", "")
            sf.write(folder / f"{file}.wav", samples / max(1, np.abs(samples).max()), room.RATE)
            sf.write(folder / "truth.wav", cap.voice, room.RATE)
    return setup.name, bleed_db, rows, ppm


def main():
    count = int(sys.argv[1]) if len(sys.argv) > 1 else 12
    levels = [float(a) for a in sys.argv[2:]] or [0.0, -10.0]
    names = room.clip_names(count)
    jobs = [(n, s, d, n == names[0]) for s in room.SETUPS for d in levels for n in names]
    with ProcessPoolExecutor(16) as pool:
        results = list(pool.map(score, jobs))
    for setup in room.SETUPS:
        for bleed_db in levels:
            these = [r for r in results if r[0] == setup.name and r[1] == bleed_db]
            drift = np.median([r[3] for r in these])
            print(f"\n{setup.name}, bleed {bleed_db:+.0f} dB over the voice, drift found {drift:.1f} of {setup.drift_ppm} ppm, "
                  f"speaker distortion {100 * room.distortion_of(setup):.1f}%")
            print(f"  {'method':<16}{'lead cut':>9}{'cut':>7}{'worst':>7}{'pitch':>7}{'false':>7}{'secs':>7}")
            for method in these[0][2]:
                rows = [r[2][method] for r in these]
                mean = {k: np.mean([row[k] for row in rows]) for k in rows[0]}
                worst = min(row["cut"] for row in rows)
                print(f"  {method:<16}{mean['lead']:>9.1f}{mean['cut']:>7.1f}{worst:>7.1f}{mean['pitch']:>7.2f}"
                      f"{mean['false']:>7.2f}{mean['seconds']:>7.2f}")


if __name__ == "__main__":
    main()
