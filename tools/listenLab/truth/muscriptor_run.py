"""MuScriptor transcription to the truth note format.

Run with data/listen/envs/muscriptor/bin/python; weights download to $HF_HOME (CC BY-NC 4.0, gated).
    muscriptor_run.py [--size large] [--dtype bfloat16] [--cfg 2] <wav>...
writes data/listen/truth/muscriptor[-<size>]/<stem>.json (the large model writes plain "muscriptor").
With --stems, each HTDemucs 6s stem of stems6.py (drums aside, which ADTOF reads) is transcribed alone,
held to its instruments, into the "muscriptor-stems" lane.
"""
import argparse
import os
import sys
import time

sys.path.insert(0, os.path.dirname(__file__))

from muscriptor import NoteEndEvent, NoteStartEvent, TranscriptionModel

import notefile


GUITARS = ["acoustic_guitar", "clean_electric_guitar", "distorted_electric_guitar"]
PARTS = {
    "vocals": ["voice"],
    "guitar": GUITARS,
    "bass": ["acoustic_bass", "electric_bass"],
    "piano": ["acoustic_piano", "electric_piano", "organ"],
    "other": None,
}
QUIET = 0.003  # a stem whose RMS sits under this is left out


def transcribe(model, wav, cfg, instruments=None):
    starts, notes = {}, []
    for ev in model.transcribe(audio=wav, cfg_coef=cfg, instruments=instruments):
        if isinstance(ev, NoteStartEvent):
            starts[ev.index] = ev
        elif isinstance(ev, NoteEndEvent):
            s = ev.start_event
            starts.pop(s.index, None)
            notes.append((s.start_time, ev.end_time, s.pitch, s.instrument))
    for s in starts.values():
        notes.append((s.start_time, s.start_time + 0.05, s.pitch, s.instrument))
    return notes


def stems(model, wav, cfg):
    import numpy as np
    import soundfile as sf
    folder = os.path.join(notefile.ROOT, "stems6", notefile.stem(wav))
    notes = []
    for part, instruments in PARTS.items():
        x, _ = sf.read(os.path.join(folder, part + ".wav"), dtype="float32")
        if np.sqrt(np.mean(x ** 2)) < QUIET:
            continue
        found = transcribe(model, os.path.join(folder, part + ".wav"), cfg, instruments)
        notes += [n for n in found if n[3] != "drums"]
    return notes


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--size", default="large")
    ap.add_argument("--dtype", default="bfloat16")
    ap.add_argument("--cfg", type=float, default=2.0)
    ap.add_argument("--stems", action="store_true")
    ap.add_argument("wavs", nargs="+")
    a = ap.parse_args()
    model = TranscriptionModel.load_model(weights_path=a.size, device="cuda", dtype=a.dtype)
    name = ("muscriptor" if a.size == "large" else f"muscriptor-{a.size}") + ("-stems" if a.stems else "")
    for wav in a.wavs:
        t = time.time()
        notes = stems(model, wav, a.cfg) if a.stems else transcribe(model, wav, a.cfg)
        notefile.write(name, wav, notes, time.time() - t)
