"""Plays the band along a real capture: the capture comes in after the drummer's lead-in at the tempo given, as a
performer would. There is no truth, so the take is for listening; its timeline carries the band's view alone.

    ../../data/listen/venv/bin/python capture.py <wav> <bpm> [beats per bar] [name]
"""
import json
import os
import sys

import numpy as np
import soundfile as sf

import band as bd
import run
import tones as tn


def take(path, bpm, beats_per_bar=4, name="capture", seconds=None, sings=True, plays=True):
    samples, rate = sf.read(path, dtype="float32")
    assert rate == tn.SR, f"resample to {tn.SR}"
    if seconds:
        samples = samples[:int(seconds * tn.SR)]
    lead = int(2 * beats_per_bar * 60 / bpm * tn.SR)
    performer = np.concatenate([np.zeros(lead, dtype=np.float32), samples])
    performer *= 0.5 / np.max(np.abs(performer))
    settings = bd.Settings(bpm, beats_per_bar, sings=sings, plays=plays)
    c, parts, audio, heard = bd.play(performer, settings)
    band = sum(run.LEVELS[m] * a for m, a in audio.items())
    mix = performer + band
    peak = np.max(np.abs(mix)) + 1e-9
    folder = f"{run.OUT}/takes/{name}"
    os.makedirs(folder, exist_ok=True)
    sf.write(f"{folder}/performer.wav", performer / peak, tn.SR)
    sf.write(f"{folder}/mix.wav", mix / peak, tn.SR)
    for m, a in audio.items():
        sf.write(f"{folder}/{m}.wav", run.LEVELS[m] * a / peak, tn.SR)
    end = len(performer) / tn.SR
    truth = {"name": name, "beatsPerBar": beats_per_bar, "uiBpm": bpm, "leadIn": lead / tn.SR, "parts": [],
             "beats": [], "chords": [], "melody": [], "end": end}
    data = run.timeline(truth, c, parts, heard)
    scores = {"endBeat": round(c.beats[min(c.end_beat, len(c.beats) - 1)] - end, 2),
              "falseRests": sum(1 for k in range(1, c.end_beat) if c.resting[k] and not c.resting[k - 1])}
    data["scores"] = scores
    data["settings"] = settings.__dict__ | {"members": list(settings.members)}
    json.dump(data, open(f"{folder}/timeline.json", "w"))
    index_path = f"{run.OUT}/takes/index.json"
    index = json.load(open(index_path)) if os.path.exists(index_path) else {}
    index[name] = {"song": name, "note": f"real capture, {bpm:g} bpm given, no truth", "stems": list(audio),
                   "scores": scores, "settings": data["settings"]}
    json.dump(dict(sorted(index.items())), open(index_path, "w"), indent=1)
    return c


if __name__ == "__main__":
    path, bpm = sys.argv[1], float(sys.argv[2])
    bpb = int(sys.argv[3]) if len(sys.argv) > 3 else 4
    c = take(path, bpm, bpb, sys.argv[4] if len(sys.argv) > 4 else "capture")
    periods = np.diff(c.beats)
    print("band bpm by bar:", " ".join(f"{60 / np.mean(periods[i:i + bpb]):.0f}" for i in range(0, len(periods), bpb * 4)))
    print("rests:", [k for k in range(1, len(c.resting)) if c.resting[k] and not c.resting[k - 1]], "end beat", c.end_beat, "of", len(c.beats))
    names = [None if i is None else run.songs.chord_name(*run.ch.CHORDS[i]) for i in c.committed]
    print("chords by bar:", " ".join(str(names[k]) for k in range(0, len(names), bpb)))
