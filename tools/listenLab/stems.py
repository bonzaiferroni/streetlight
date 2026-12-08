"""Deep separation into stems (HTDemucs: drums, bass, other, vocals), timed, kept in `data/listen/stems` as
`<name>.<stem>.wav` at 44.1 kHz mono.

    python stems.py [threads] name=path ...     # separate each recording
"""

import os
import sys
import time

import numpy as np
import soundfile as sf
import torch

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
STEMS = os.path.join(ROOT, "stems")
_model = None


def model():
    global _model
    if _model is None:
        from demucs.pretrained import get_model
        _model = get_model("htdemucs")
        _model.eval()
    return _model


def separate(samples, rate):
    """{stem: mono samples at [rate]} of mono [samples], and the seconds it took."""
    import torchaudio
    m = model()
    x = torch.tensor(samples, dtype=torch.float32)
    if rate != m.samplerate:
        x = torchaudio.functional.resample(x, rate, m.samplerate)
    wav = torch.stack([x, x])[None]
    mean, std = wav.mean(), wav.std()
    from demucs.apply import apply_model
    t = time.time()
    with torch.no_grad():
        out = apply_model(m, (wav - mean) / std, shifts=0, split=True, overlap=0.25, progress=False)[0]
    seconds = time.time() - t
    out = (out * std + mean).mean(1)
    if rate != m.samplerate:
        out = torchaudio.functional.resample(out, m.samplerate, rate)
    return {s: out[i].numpy() for i, s in enumerate(m.sources)}, seconds


def path(name, stem):
    return os.path.join(STEMS, f"{name}.{stem}.wav")


def load(name, stem):
    x, _ = sf.read(path(name, stem))
    return x


if __name__ == "__main__":
    args = sys.argv[1:]
    if args and args[0].isdigit():
        torch.set_num_threads(int(args.pop(0)))
    os.makedirs(STEMS, exist_ok=True)
    for arg in args:
        name, src = arg.split("=", 1)
        x, r = sf.read(src)
        if x.ndim > 1:
            x = x.mean(1)
        stems, seconds = separate(x, r)
        for s, v in stems.items():
            sf.write(path(name, s), v, r)
        print(f"{name}: {seconds:.1f} s for {len(x) / r:.1f} s", flush=True)


def salami_dev(threads=4):
    """Separates every dev-set SALAMI song not yet separated."""
    import devset
    import salami
    torch.set_num_threads(threads)
    for song in devset.songs():
        name = f"salami-{song}"
        if os.path.exists(path(name, "vocals")):
            continue
        x = salami.audio(song)
        stems, seconds = separate(np.asarray(x, dtype=np.float32), salami.RATE)
        for s, v in stems.items():
            sf.write(path(name, s), v, salami.RATE)
        print(f"{name}: {seconds:.1f} s for {len(x) / salami.RATE:.1f} s", flush=True)
