"""The voice as a section cue: Spleeter's vocal stem (`spleeter.py`) read as the vocal share of each frame, the
vocal energy against the accompaniment's from 200 Hz to 4 kHz in dB, kept beside each Waveform Profile as
`<name>.vocal.npz`. Sections test it two ways: naming a section without voice an Instrumental, and steps in the
voice as a novelty cue for bounds. Read with the cures of `ghosts.py` (the end cut and joined edges).

    python vocals.py build      # vocal shares for the dev set and the reference sets
    python vocals.py            # names and bounds with and without the voice
"""

import os
import sys
import time
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import barsnap
import bounds as bd
import field
import ghosts as gh
import salami
import sectionnames as sn
import segment as sg
import spleeter as sp
import waveprofile as wp

LOW_HZ, HIGH_HZ = 200, 4000
VOICED_DB = -6.0
# the profiles read: "" for the lab's own beats, "bt." for Beat This's (`beatthis.py`)
PREFIX = os.environ.get("PROFILE_PREFIX", "")


def vocal_share(samples):
    """The vocal share of each Spleeter frame in dB, and the seconds the separation took."""
    t = time.time()
    st, _, _ = sp.stems(samples, sp.RATE)
    lo, hi = int(LOW_HZ / sp.RATE * sp.N_FFT), int(HIGH_HZ / sp.RATE * sp.N_FFT)
    v = (st["vocals"][:, lo:hi] ** 2).sum(1)
    a = (st["accompaniment"][:, lo:hi] ** 2).sum(1)
    return (10 * np.log10((v + 1e-9) / (a + 1e-9))).astype(np.float32), time.time() - t


def path(name):
    return os.path.join(wp.PROFILES, name + ".vocal.npz")


def build(name):
    if os.path.exists(path(name)):
        return name, None
    if name.startswith("salami-"):
        samples = field.load(os.path.join(salami.AUDIO, name[len("salami-"):] + ".mp3"))
    else:
        samples = field.load(os.path.join(wp.ROOT, wp.CAPTURES[name]))
    share, seconds = vocal_share(samples)
    np.savez_compressed(path(name), share=share, hop=sp.HOP / sp.RATE)
    return name, seconds


def beat_voiced(p):
    """The share of each beat's frames whose vocal share stands above [VOICED_DB]."""
    with np.load(path(p["name"])) as d:
        share, hop = d["share"], float(d["hop"])
    voiced = share > VOICED_DB
    beats = p["beat_times"]
    edges = np.append(beats, float(p["duration"]))
    return np.array([voiced[int(a / hop):max(int(a / hop) + 1, int(b / hop))].mean() if int(a / hop) < len(voiced)
                     else 0.0 for a, b in zip(edges[:-1], edges[1:])])


def healed(f, edges, letters, step=4, z_threshold=1.5):
    """[edges] and [letters] with each section whose letter is its own split in two where both halves then share a
    letter with another section, at the split on a bar line that most raises their alignment."""
    edges, letters = list(edges), list(letters)
    i = 0
    while i < len(letters):
        if letters.count(letters[i]) > 1:
            i += 1
            continue
        a, e = edges[i], edges[i + 1]
        best = None
        for k in range(a + 4 * step, e - 4 * step + 1, step):
            trial = edges[:i + 1] + [k] + edges[i + 1:]
            lt = bd.letters_by_alignment(f, trial, z_threshold)
            if lt.count(lt[i]) > 1 and lt.count(lt[i + 1]) > 1 and lt[i] != lt[i + 1]:
                m = bd.alignment_matrix(f, trial)
                score = sorted(m[i][np.arange(len(m)) != i])[-1] + sorted(m[i + 1][np.arange(len(m)) != i + 1])[-1]
                if best is None or score > best[0]:
                    best = (score, trial, lt)
        if best is None:
            i += 1
            continue
        _, edges, letters = best
        i += 2
    return edges, letters


def spans(p, vocal_names=False, vocal_bounds=0.0, sung=0.15, half=8, merge=False, heal=False):
    """[gh.spans] with both cures, the voice adding [vocal_bounds] times its step novelty to the bound curve, and,
    with [vocal_names], each middle section sung on fewer than [sung] of its beats named Instrumental, its group
    kept out of the verse and chorus."""
    f = bd.features(p)
    beats = p["beat_times"]
    voiced = beat_voiced(p) if (vocal_names or vocal_bounds) else None
    first = int(np.searchsorted(beats, float(p["start"])))
    last = int(np.searchsorted(beats, gh.music_end(p)))
    curve = bd.novelty(f)
    if vocal_bounds:
        curve = curve + vocal_bounds * bd.z(bd.step(voiced, half))
    peaks = barsnap.snapped(f, sg.peaks(curve, 16), "near contrast")
    edges = [first] + sorted({b for b in peaks if first + 4 <= b < last - 4}) + [last]
    letters = bd.letters_by_alignment(f, edges, 1.5)
    if heal:
        edges, letters = healed(f, edges, letters)
    if merge:
        edges, letters = bd.merge(edges, letters)
    end = lambda e: float(beats[e]) if e < len(beats) else float(p["duration"])
    spans_ = [(float(beats[a]), end(e)) for a, e in zip(edges[:-1], edges[1:])]
    n = len(spans_)
    groups = list(letters)
    unsung = [False] * n
    if vocal_names:
        unsung = [voiced[a:e].mean() < sung for a, e in zip(edges[:-1], edges[1:])]
        # an unsung middle section stands apart from the sung groups, so it takes no verse or chorus
        groups = [f"unsung{i}" if unsung[i] and 0 < i < n - 1 else g for i, g in enumerate(groups)]
    names = sn.name_sections([dict(bars=sn.bars_of(a, b, p["bpm"]), group=g) for (a, b), g in zip(spans_, groups)],
                             edge_runs=True)
    if vocal_names:
        names = [("Instrumental" if unsung[i] and name not in ("Intro", "Outro") else name)
                 for i, name in enumerate(names)]
    out = []
    for (a, b), name in zip(spans_, names):
        if out and name in ("Intro", "Outro") and out[-1][2] == name:
            out[-1] = (out[-1][0], b, name)
        else:
            out.append((a, b, name))
    return out


VARIANTS = {
    "cures": {},
    "names by voice": dict(vocal_names=True),
    "names by voice, sung .3": dict(vocal_names=True, sung=0.3),
    "bounds by voice .5": dict(vocal_bounds=0.5),
    "bounds by voice 1": dict(vocal_bounds=1.0),
    "both, bounds .5": dict(vocal_names=True, vocal_bounds=0.5),
    "both, bounds 1": dict(vocal_names=True, vocal_bounds=1.0),
}


def score_salami(args):
    song, variant = args
    truth = sn.salami_truth(song)
    if not truth or len(truth) < 2:
        return None
    p = bd.profile(f"{PREFIX}salami-{song}")
    out = spans(p, **VARIANTS[variant])
    est = np.array([a for a, _, _ in out[1:]])
    ref = np.array(sorted({a for a, *_ in truth[1:]}))
    return sn.score(truth, out), sg.hit_f(est, ref, 3.0)[0], sg.hit_f(est, ref, 0.5)[0]


def score_reference(args):
    song, variant = args
    p = bd.profile(f"{PREFIX}{song}.capture")
    t, truth = gh.truth_of(song)
    out = spans(p, **VARIANTS[variant])
    bar = 240 / t["bpm"]
    est = np.array([a for a, _, _ in out[1:]])
    ref = np.array([a for a, _, _ in truth[1:]])
    return dict(song=song, names=sn.score(truth, out), count=len(out), true=len(truth),
                half=sg.hit_f(est, ref, bar / 2)[0], bar=sg.hit_f(est, ref, bar * 1.5)[0],
                sections=" ".join(f"{n[:2]}{a:.0f}" for a, _, n in out))


def songs():
    import devset
    return [s for s in devset.songs() if os.path.exists(path(f"salami-{s}"))]


def main():
    for variant in VARIANTS:
        with ProcessPoolExecutor(8) as pool:
            sal = np.array([r for r in pool.map(score_salami, [(s, variant) for s in songs()]) if r])
            refs = list(pool.map(score_reference, [(s, variant) for s in bd.REFERENCES]))
        print(f"{variant:24} SALAMI n={len(sal)} names {sal[:, 0].mean():.3f} F3 {sal[:, 1].mean():.3f} "
              f"F.5 {sal[:, 2].mean():.3f} | "
              + " ".join(f"{r['song']} {r['names']:.2f} {r['count']}/{r['true']} {r['half']:.2f}/{r['bar']:.2f}"
                         for r in refs), flush=True)
        if "-v" in sys.argv:
            for r in refs:
                print("   ", r["song"], r["sections"])


if __name__ == "__main__":
    if sys.argv[1:2] == ["build"]:
        import devset
        names = [f"{s}.capture" for s in bd.REFERENCES] + [f"salami-{s}" for s in devset.songs()]
        with ProcessPoolExecutor(4) as pool:
            for name, seconds in pool.map(build, names):
                print(name, f"{seconds:.1f} s" if seconds else "kept", flush=True)
    else:
        main()
