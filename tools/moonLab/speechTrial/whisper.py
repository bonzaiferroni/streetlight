"""Transcribes each utterance in data/voice/turns with Whisper large-v3-turbo as the ear does, as JSON lines."""
import glob, json, os, time, wave

import numpy as np
from faster_whisper import WhisperModel

TURNS = os.path.join(os.path.dirname(__file__), "../../../data/voice/turns")
model = WhisperModel("large-v3-turbo", device="cuda", compute_type="float16")


def read(path):
    with wave.open(path) as file:
        return np.frombuffer(file.readframes(file.getnframes()), np.int16).astype(np.float32) / 32767


paths = sorted(glob.glob(f"{TURNS}/*.wav"))
model.transcribe(read(paths[0]), language="en")  # warm up
for path in paths:
    start = time.perf_counter()
    segments, _ = model.transcribe(read(path), language="en", beam_size=5, initial_prompt="Ahoy, Leadline, matey. Aye, greenlight. Over.",
                                   condition_on_previous_text=False)
    text = " ".join(it.text.strip() for it in segments).strip()
    print(json.dumps({"name": os.path.basename(path)[:-4], "text": text, "seconds": round(time.perf_counter() - start, 3)}), flush=True)
