"""Beat This (Foscarin, Schlüter & Widmer, ISMIR 2024) as the beat and downbeat tracker: Waveform Profiles rebuilt on
its beats, its tempo and the downbeat phase its downbeats give, kept as `bt.<name>` beside the lab's own, so the
section code can read either. The vocal shares, which do not depend on beats, are shared with the lab's profile.

    python beatthis.py [small0|final0]      # profiles for the reference captures and the dev set
"""

import os
import sys
import tempfile
import time

import numpy as np
import soundfile as sf

import audiocheck as ac
import field
import salami
import songsim as ss
import vocals
import waveprofile as wp

_tracker = {}


def track(samples, rate, checkpoint="final0"):
    """(beats, downbeats) in seconds, and the seconds it took."""
    import torch
    torch.set_num_threads(int(os.environ.get("BT_THREADS", "4")))
    from beat_this.inference import File2Beats
    if checkpoint not in _tracker:
        _tracker[checkpoint] = File2Beats(checkpoint_path=checkpoint, device="cpu", dbn=False)
    with tempfile.NamedTemporaryFile(suffix=".wav", dir=os.environ.get("TMPDIR")) as f:
        sf.write(f.name, samples, rate)
        t = time.time()
        beats, downs = _tracker[checkpoint](f.name)
    return np.asarray(beats), np.asarray(downs), time.time() - t


def build(samples, rate, checkpoint="final0"):
    beats, downs, seconds = track(samples, rate, checkpoint)
    f = ss.analyze(samples, rate, true_beats=beats)
    nearest = [int(np.argmin(np.abs(beats - d))) for d in downs]
    phase = int(np.bincount([i % 4 for i in nearest], minlength=4).argmax()) if nearest else 0
    level = ac.levels(samples, rate)
    onset = ac.onset_strength(samples, rate)
    periodic = ac.aperiodicity(samples, rate, wp.TICK)
    return dict(
        rate=rate, duration=len(samples) / rate, bpm=60 / np.median(np.diff(beats)), meter=4, phase=phase,
        start=ac.music_start(samples, rate), tracker_seconds=seconds, downbeat_times=downs,
        frame_level=level.astype(np.float32), frame_band_level=ac.band_levels(samples, rate).astype(np.float32),
        frame_onset=onset.astype(np.float32), tick_periodic=periodic.astype(np.float32),
        tick_voice=wp.voice_strength(samples, rate).astype(np.float32),
        beat_times=beats, beat_chroma=f["treble"], beat_bass=f["bass"], beat_mfcc=f["mfcc"],
        beat_level=wp.pooled(10 ** (level / 10), ac.HOP, beats), beat_onset=wp.pooled(onset, ac.HOP, beats),
        beat_periodic=wp.pooled(periodic < ac.PERIODIC_DIP, wp.TICK, beats),
        beat_voice=wp.pooled(wp.voice_strength(samples, rate), wp.TICK, beats),
    )


def make(name, checkpoint="final0"):
    out = os.path.join(wp.PROFILES, f"bt.{name}.npz")
    if os.path.exists(out):
        return name, None
    if name.startswith("salami-"):
        samples = field.load(os.path.join(salami.AUDIO, name[len("salami-"):] + ".mp3"))
    else:
        samples = field.load(os.path.join(wp.ROOT, wp.CAPTURES[name]))
    p = build(samples, field.RATE, checkpoint)
    np.savez_compressed(out, **p)
    link = vocals.path(f"bt.{name}")
    if not os.path.exists(link) and os.path.exists(vocals.path(name)):
        os.symlink(os.path.basename(vocals.path(name)), link)
    return name, float(p["tracker_seconds"])


if __name__ == "__main__":
    import bounds as bd
    import devset
    checkpoint = sys.argv[1] if sys.argv[1:] else "final0"
    for name in [f"{s}.capture" for s in bd.REFERENCES] + [f"salami-{s}" for s in devset.songs()]:
        name, seconds = make(name, checkpoint)
        print(name, f"{seconds:.1f} s" if seconds else "kept", flush=True)
