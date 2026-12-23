#!/opt/kokoro-tts/venv/bin/python
"""Writes [text] as speech to [path], a wav, with the voice of the Kokoro server. Run by `bonvoya.py say`."""
import sys

import soundfile
from kokoro_onnx import Kokoro

MODELS = "/opt/kokoro-tts/models"
VOICE = "af_bella"

text, path = sys.argv[1], sys.argv[2]
samples, rate = Kokoro(f"{MODELS}/kokoro-v1.0.onnx", f"{MODELS}/voices.bin").create(text, voice=VOICE)
soundfile.write(path, samples, rate)
