"""Sung notes from Spleeter's vocal stem against the mix (MIR-1K, a fifth of the clips, voice +5 and 0 dB over the
accompaniment), scored as `voicenotes.py` scores them: the salience melody cut into notes on the mix and on the stem,
and Basic Pitch (Bittner et al. 2022, ONNX) on the stem, its overlapping notes resolved to the louder.

    python stemnotes.py
"""

import os
import tempfile
import time
from concurrent.futures import ProcessPoolExecutor

os.environ.setdefault("OMP_NUM_THREADS", "1")

import numpy as np
import soundfile as sf

import melody as me
import mir1k
import salience as sa
import spleeter as sp

RATIOS = (5, 0)
_model = None


def basic_pitch_notes(samples, rate):
    """Basic Pitch's notes of [samples] as `melody.segment` gives them, one at a time, and the seconds it took."""
    global _model
    import basic_pitch
    from basic_pitch.inference import Model, predict
    if _model is None:
        _model = Model(os.path.join(os.path.dirname(basic_pitch.__file__), "saved_models/icassp_2022/nmp.onnx"))
    with tempfile.NamedTemporaryFile(suffix=".wav", dir=os.environ.get("TMPDIR")) as f:
        sf.write(f.name, samples, rate)
        t = time.time()
        _, _, events = predict(f.name, _model, minimum_note_length=100)
        seconds = time.time() - t
    events = sorted(events, key=lambda e: -e[3])
    kept = []
    for start, end, pitch, amp, _ in events:
        if all(end <= a or start >= b for a, b, _ in kept):
            kept.append((start, end, pitch))
    return [dict(time=a, midi=float(p), duration=b - a) for a, b, p in sorted(kept)], seconds


def one(clip):
    ref_t, ref_m = mir1k.pitch(clip)
    ref = me.segment(ref_t, ref_m, min_duration=0.1, jump=0.6)
    out = {}
    for ratio in RATIOS:
        x = mir1k.mix(clip, ratio)
        stem = sp.separated(x)["vocals"]
        for source, samples in (("mix", x), ("stem", stem)):
            times, midi, _ = sa.melody(samples, 44100, harmonics=6, alpha=0.6)
            est = me.segment(times, midi, min_duration=0.1, jump=0.6)
            out[(ratio, f"salience on {source}")] = (me.note_f(est, ref, 0.05)[0], me.note_f(est, ref, 0.1)[0])
        est, _ = basic_pitch_notes(stem, 44100)
        out[(ratio, "basic pitch on stem")] = (me.note_f(est, ref, 0.05)[0], me.note_f(est, ref, 0.1)[0])
    return out


def main():
    clips = mir1k.clips()[::5]
    with ProcessPoolExecutor(10) as pool:
        res = list(pool.map(one, clips, chunksize=4))
    for key in res[0]:
        ratio, method = key
        print(f"+{ratio} dB {method:22} note F {np.mean([r[key][0] for r in res]):.3f} @50ms, "
              f"{np.mean([r[key][1] for r in res]):.3f} @100ms", flush=True)


if __name__ == "__main__":
    main()
