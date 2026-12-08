"""The truth note format every lab transcriber writes, read by the review page.

data/listen/truth/<model>/<stem>.json:
    {"model", "audio", "seconds" (run time), "notes": [[start, end, pitch, instrument], ...]}
Drum notes carry the GM drum key as pitch and instrument "drums".
Plain stdlib, so every model's venv can import it.
"""
import json
import os

ROOT = os.path.join(os.path.dirname(__file__), "../../../data/listen")
TRUTH = os.path.join(ROOT, "truth")

# General MIDI program families, by program // 8
FAMILIES = ["piano", "chromatic_percussion", "organ", "acoustic_guitar", "electric_guitar", "bass", "strings",
            "ensemble", "brass", "reed", "pipe", "synth_lead", "synth_pad", "synth_effects", "ethnic",
            "percussive", "sound_effects"]
GUITARS = {24: "acoustic_guitar", 25: "acoustic_guitar", 26: "clean_electric_guitar", 27: "clean_electric_guitar",
           28: "clean_electric_guitar", 29: "distorted_electric_guitar", 30: "distorted_electric_guitar",
           31: "electric_guitar", 32: "acoustic_bass", 33: "electric_bass", 34: "electric_bass",
           35: "electric_bass", 52: "choir", 53: "choir", 54: "choir"}
VOICES = {100: "voice", 101: "voice_chorus"}  # YourMT3+ reserves these for singing


def program_name(program):
    if program in VOICES:
        return VOICES[program]
    if program in GUITARS:
        return GUITARS[program]
    return FAMILIES[program // 8] if program < 128 else f"program_{program}"


def stem(wav):
    return os.path.splitext(os.path.basename(wav))[0]


def path(model, wav_or_stem):
    return os.path.join(TRUTH, model, stem(wav_or_stem) + ".json")


def write(model, wav, notes, seconds):
    out = path(model, wav)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    notes = sorted([round(float(s), 3), round(float(e), 3), int(p), str(i)] for s, e, p, i in notes)
    with open(out, "w") as f:
        json.dump({"model": model, "audio": os.path.basename(wav), "seconds": round(seconds, 1), "notes": notes}, f)
    print(f"{model} {stem(wav)}: {len(notes)} notes in {seconds:.1f} s")


def read(model, wav_or_stem):
    with open(path(model, wav_or_stem)) as f:
        return json.load(f)
