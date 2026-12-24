"""Transcribes each utterance in data/voice/turns with Parakeet TDT through onnx-asr, as JSON lines of name, text and seconds."""
import glob, json, os, sys, time

import onnx_asr

MODEL = sys.argv[1] if len(sys.argv) > 1 else "nemo-parakeet-tdt-0.6b-v2"
TURNS = os.path.join(os.path.dirname(__file__), "../../../data/voice/turns")

model = onnx_asr.load_model(MODEL, providers=["CUDAExecutionProvider", "CPUExecutionProvider"])
model.recognize(sorted(glob.glob(f"{TURNS}/*.wav"))[0])  # warm up
for path in sorted(glob.glob(f"{TURNS}/*.wav")):
    start = time.perf_counter()
    text = model.recognize(path)
    print(json.dumps({"name": os.path.basename(path)[:-4], "text": text, "seconds": round(time.perf_counter() - start, 3)}), flush=True)
