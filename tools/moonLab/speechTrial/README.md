# Speech Trial

Scores the speech models of bonvoya's voice mode on the navigator's own voice. It mirrors `transcribe` in [`tools/bonvoya/voice.py`](../../bonvoya/voice.py): `whisper.py` runs Whisper large-v3-turbo with the ear's settings and prompt, and `parakeet.py` runs NVIDIA's Parakeet TDT 0.6B v2 through `onnx-asr`. Each transcribes every utterance the ear kept in `data/voice/turns` and prints JSON lines of name, text and seconds.

```sh
L=$(ls -d data/voice/venv/lib/python3*/site-packages/nvidia/*/lib | paste -sd:)
LD_LIBRARY_PATH=$L data/voice/venv/bin/python tools/moonLab/speechTrial/whisper.py > whisper.jsonl
L=$(ls -d data/voice/trial/lib/python3*/site-packages/nvidia/*/lib | paste -sd:)
LD_LIBRARY_PATH=$L data/voice/trial/bin/python tools/moonLab/speechTrial/parakeet.py > parakeet.jsonl
```

`data/voice/trial` is a venv of its own, `pip install "onnx-asr[gpu,hub]" soundfile` and the `nvidia-*-cu12` libraries (curand, cufft, cuda-runtime, cublas, cudnn 9), so the running ear is not disturbed. Findings are in `notes.md`.
