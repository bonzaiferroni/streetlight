"""Runs experiments over GuitarSet and prints their scores, overall and by style.

An experiment is a function of (Frames, samples, label) returning {"key": guesses} and/or {"tempo": guesses}.
"""

import multiprocessing as mp
import sys

import baseline as b
import guitarset
import score

EXPERIMENTS = {}


def experiment(fn):
    EXPERIMENTS[fn.__name__] = fn
    return fn


def _one(args):
    track, label, names, limit_seconds = args
    samples = guitarset.audio(track)
    if limit_seconds:
        samples = samples[: int(limit_seconds * label["rate"])]
    frames = b.Frames(samples, label["rate"])
    return track, label, {n: EXPERIMENTS[n](frames, samples, label) for n in names}


def run(names, styles=("comp", "solo"), limit_seconds=None, workers=8, track_filter=None):
    items = [(t, l, names, limit_seconds) for t, l in guitarset.tracks()
             if l["style"] in styles and (track_filter is None or track_filter(t, l))]
    with mp.Pool(workers) as pool:
        outputs = pool.map(_one, items, chunksize=2)
    report(outputs, names)
    return outputs


def report(outputs, names):
    for name in names:
        for style in (None, "comp", "solo"):
            rows = [(l, r[name]) for _, l, r in outputs if style is None or l["style"] == style]
            if not rows:
                continue
            tag = f"{name}[{style or 'all'}]"
            if "key" in rows[0][1]:
                score.show(tag + " key", score.key_report([(r["key"], l["key_index"]) for l, r in rows]))
            if "tempo" in rows[0][1]:
                score.show(tag + " tempo", score.tempo_report([(r["tempo"], l["tempo"]) for l, r in rows]))
        sys.stdout.flush()


@experiment
def shipped(frames, samples, label):
    return dict(key=b.key_guesses(b.clip_chroma(frames)),
                tempo=b.tempo_guesses(b.fluxes_of(frames), frames.hop_seconds))


if __name__ == "__main__":
    run(sys.argv[1:] or ["shipped"])
