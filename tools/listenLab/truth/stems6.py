"""Six-stem separation (HTDemucs 6s, GPU) and the per-stem transcribers that run in the lab venv.

    stems6.py <wav>...
writes data/listen/stems6/<stem>/{vocals,drums,bass,guitar,piano,other}.wav (stereo, 44.1 kHz), then
truth lanes "adtof" (drum stem, ADTOF-pytorch) and "basicpitch-bass" (bass stem, Basic Pitch).
muscriptor_run.py --stems reads the same folders for the "muscriptor-stems" lane.
"""
import os
import sys
import tempfile
import time

import numpy as np
import soundfile as sf
import torch

sys.path.insert(0, os.path.dirname(__file__))
import notefile

STEMS = os.path.join(notefile.ROOT, "stems6")


def folder(wav):
    return os.path.join(STEMS, notefile.stem(wav))


def separate(wav):
    import torchaudio
    from demucs.apply import apply_model
    from demucs.pretrained import get_model
    m = get_model("htdemucs_6s").to("cuda").eval()
    x, rate = sf.read(wav, dtype="float32", always_2d=True)
    x = torch.from_numpy(x.T.copy())
    if x.shape[0] == 1:
        x = x.repeat(2, 1)
    if rate != m.samplerate:
        x = torchaudio.functional.resample(x, rate, m.samplerate)
    mean, std = x.mean(), x.std()
    t = time.time()
    with torch.no_grad():
        out = apply_model(m, ((x - mean) / std)[None].to("cuda"), shifts=1, split=True, overlap=0.25,
                          progress=False, device="cuda")[0]
    seconds = time.time() - t
    out = (out * std + mean).cpu()
    os.makedirs(folder(wav), exist_ok=True)
    for i, s in enumerate(m.sources):
        sf.write(os.path.join(folder(wav), s + ".wav"), out[i].numpy().T, m.samplerate)
    print(f"htdemucs_6s {notefile.stem(wav)}: {seconds:.1f} s")


def drums(wav):
    import pretty_midi
    from adtof_pytorch import transcribe_to_midi
    t = time.time()
    with tempfile.NamedTemporaryFile(suffix=".mid") as f:
        transcribe_to_midi(os.path.join(folder(wav), "drums.wav"), f.name, device="cuda")
        midi = pretty_midi.PrettyMIDI(f.name)
    notes = [(n.start, n.start + 0.05, n.pitch, "drums") for i in midi.instruments for n in i.notes]
    notefile.write("adtof", wav, notes, time.time() - t)


def bass(wav):
    import basic_pitch
    from basic_pitch.inference import Model, predict
    onnx = os.path.join(os.path.dirname(basic_pitch.__file__), "saved_models/icassp_2022/nmp.onnx")
    t = time.time()
    _, _, events = predict(os.path.join(folder(wav), "bass.wav"), Model(onnx), maximum_frequency=500)
    notes = [(s, e, p, "electric_bass") for s, e, p, *_ in events]
    notefile.write("basicpitch-bass", wav, notes, time.time() - t)


if __name__ == "__main__":
    for wav in sys.argv[1:]:
        if not os.path.exists(os.path.join(folder(wav), "other.wav")):
            separate(wav)
        drums(wav)
        bass(wav)
