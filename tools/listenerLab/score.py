"""Scores the listener chain on dumps against MusicScribe's notes, stage by stage.

    data/listen/envs/yourmt3/bin/python score.py [variant ...]

The "kt" row scores kotlin.notes.json, which ListenedNotesLab writes (./gradlew :model:jvmTest --tests
"*ListenedNotesLab*"); the "kotlin" variant is the port of what the Kotlin chain does now, to match it against.

Each dump folder under data/ddump with a scribe.notes.json is scored. Notes are scored with mir_eval's transcription
metrics (onset within 50 ms, pitch within 50 cents after snapping to whole semitones); "+off" also asks the offset to
land within 20% of the note or 50 ms. Frames are scored as melody extraction is: voicing recall/false alarm and raw
pitch accuracy within a semitone, against the truth notes as a frame-wise reference.
"""
import glob
import json
import math
import os
import statistics
import sys

import mir_eval
import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import chain

DUMPS = os.path.join(os.path.dirname(__file__), "..", "..", "data", "ddump")
VARIANTS = {
    "base": {},
    "yin.20": dict(yin=0.20),
    "yin.25": dict(yin=0.25),
    "yin.30": dict(yin=0.30),
    "pyin": dict(pyin=True),
    "legato.25": dict(legato_gap=0.25),
    "legato.40": dict(legato_gap=0.40),
    "yin.25+legato.40": dict(yin=0.25, legato_gap=0.40),
    "pyin+legato.40": dict(pyin=True, legato_gap=0.40),
    "lead.05": dict(lead=0.05),
    "lead.08": dict(lead=0.08),
    "lead.12": dict(lead=0.12),
    "onset.15": dict(onset_reach=0.15),
    "onset.25": dict(onset_reach=0.25),
    "onset.15+lead.08": dict(onset_reach=0.15, lead=0.08),
    "lead.08+legato.40": dict(lead=0.08, legato_gap=0.40),
    "pyin+lead.08+legato.40": dict(pyin=True, lead=0.08, legato_gap=0.40),
    "settle.3": dict(settle=0.3),
    "onset.15+lead.08+legato.40": dict(onset_reach=0.15, lead=0.08, legato_gap=0.40),
    "onset.15+lead.08+legato.40+settle.3": dict(onset_reach=0.15, lead=0.08, legato_gap=0.40, settle=0.3),
    "kotlin": dict(onset_reach=0.15, lead=0.08, legato_gap=0.40),
}
AUDIO = {}


def frames_of(folder, dump, v):
    """The frames a variant reads: the dump's own, or recomputed from its audio by YIN or pYIN."""
    import yin
    if "yin" not in v and "pyin" not in v:
        return None
    if folder not in AUDIO:
        x = yin.decode(os.path.join(folder, "audio.ogg"))
        AUDIO[folder] = (x, yin.cmndf_frames(x))
    x, cms = AUDIO[folder]
    if "yin" in v:
        return yin.frames(x, v["yin"], cms)
    import librosa
    key = folder + "pyin"
    if key not in AUDIO:
        f0, voiced, prob = librosa.pyin(x, fmin=60, fmax=1100, sr=yin.RATE, frame_length=yin.FRAME, hop_length=yin.HOP,
                                        center=False)
        AUDIO[key] = [dict(seconds=(i * yin.HOP + yin.FRAME / 2) / yin.RATE, hertz=float(h) if v_ else None,
                           confidence=1.0, rms=c[2]) for i, (h, v_, c) in enumerate(zip(f0, voiced, cms[0]))]
    return AUDIO[key]


def hz(m):
    return 440 * 2 ** ((np.asarray(m, float) - 69) / 12)


def note_scores(ref, est):
    ri, rp = np.array([[a, b] for a, b, _ in ref]), hz([p for *_, p in ref])
    if not est:
        return 0, 0
    ei, ep = np.array([[a, b] for a, b, _ in est]), hz([p for *_, p in est])
    on = mir_eval.transcription.precision_recall_f1_overlap(ri, rp, ei, ep, offset_ratio=None)[2]
    off = mir_eval.transcription.precision_recall_f1_overlap(ri, rp, ei, ep)[2]
    return on, off


def grid_scores(dump, ref, est):
    """F of notes on the dump's grid: start on the same step (or one step off for the second), same pitch."""
    step = dump["snapTicks"] * dump["secondsPerTick"]
    at = lambda t: round((t - dump["startSeconds"]) / step)
    r = [(at(a), p) for a, b, p in ref]
    e = [(at(a), p) for a, b, p in est]
    out = []
    for slack in (0, 1):
        used, hit = set(), 0
        for t, p in e:
            j = next((j for j, (rt, rp) in enumerate(r) if j not in used and abs(rt - t) <= slack and rp == p), None)
            if j is not None:
                used.add(j)
                hit += 1
        out.append(2 * hit / (len(r) + len(e)) if e else 0)
    return out


def legato(notes):
    """The share of each note's time to the next that it sounds, over notes less than a second apart."""
    shares = [(b - a) / (n - a) for (a, b, _), (n, *_) in zip(notes, notes[1:]) if n - a < 1.0]
    return statistics.median(shares) if shares else float("nan")


def frame_scores(dump, line, ref):
    times = [f["seconds"] for f in dump["frames"]]
    truth = [next((p for a, b, p in ref if a <= t < b), None) for t in times]
    voiced = [t is not None for t in truth]
    est = [not math.isnan(m) for m in line]
    recall = sum(v and e for v, e in zip(voiced, est)) / max(sum(voiced), 1)
    false_alarm = sum(e and not v for v, e in zip(voiced, est)) / max(len(voiced) - sum(voiced), 1)
    pitch = [abs(m - t) <= 0.5 for m, t in zip(line, truth) if t is not None and not math.isnan(m)]
    octave = [abs(abs(m - t) - 12) <= 0.5 for m, t in zip(line, truth) if t is not None and not math.isnan(m)]
    return recall, false_alarm, sum(pitch) / max(len(pitch), 1), sum(octave) / max(len(octave), 1)


def main(names):
    folders = sorted(f for f in glob.glob(os.path.join(DUMPS, "*")) if os.path.exists(os.path.join(f, "scribe.notes.json")))
    for name in names or list(VARIANTS):
        print(f"== {name}")
        for folder in folders:
            dump = json.load(open(os.path.join(folder, "listen.json")))
            ref = [(a, b, p) for a, b, p, _ in json.load(open(os.path.join(folder, "scribe.notes.json")))["notes"]]
            v = VARIANTS[name]
            line, spans, notes = chain.run(dump, frames_of(folder, dump, v),
                                           **{k: x for k, x in v.items() if k not in ("yin", "pyin")})
            rec, fa, pitch, octv = frame_scores(dump, line, ref)
            at = lambda tick: dump["startSeconds"] + tick * dump["secondsPerTick"]
            app = [(at(n["tick"]), at(n["tick"] + n["ticks"]), n["midi"]) for n in dump["notes"]]
            sp = [(a, b, round(m)) for a, b, m in spans]
            kotlin_path = os.path.join(folder, "kotlin.notes.json")
            kotlin = [(at(n["tick"]), at(n["tick"] + n["ticks"]), n["midi"]) for n in json.load(open(kotlin_path))] \
                if os.path.exists(kotlin_path) else []
            print(f"  {os.path.basename(folder)[15:34]}  frames: voiced {rec:.2f} false {fa:.2f} pitch {pitch:.2f} "
                  f"octave {octv:.2f}")
            for label, est in (("app", app), ("spans", sp), ("notes", notes), ("kt", kotlin)):
                on, off = note_scores(ref, est)
                g0, g1 = grid_scores(dump, ref, est)
                lens = statistics.median(b - a for a, b, _ in est) if est else 0
                print(f"    {label:5s} n={len(est):3d}/{len(ref)} onF {on:.2f} +offF {off:.2f} "
                      f"grid {g0:.2f} grid±1 {g1:.2f} medlen {lens:.2f} legato {legato(est):.2f}")
        ref_len = statistics.median(b - a for a, b, _ in ref)
        print(f"  truth medlen {ref_len:.2f} legato {legato(ref):.2f}")


if __name__ == "__main__":
    main(sys.argv[1:])
