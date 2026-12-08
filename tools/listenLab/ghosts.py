"""Ghost sections: the near-silent Intro and Outro around the real ones. Two cures, read from Waveform Profiles:
where the music ends, found as `audiocheck.music_start` finds where it begins, run backward; and edge sections of
one name joined, so an Intro that runs on through edge material is one section.

    python ghosts.py ends       # the end against SALAMI's closing silence and the reference captures
    python ghosts.py            # sections and names with each cure, on the dev set and the reference sets
"""

import json
import os
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import audiocheck as ac
import barsnap
import bounds as bd
import salami
import sectionnames as sn
import segment as sg
import waveprofile as wp

ROOT = bd.ROOT
TICK = 0.05


def music_end(p, walk=True):
    """
    The seconds the music of profile [p] ends, or its duration: [ac.music_start] on the recording run backward, from
    its band levels and periodic ticks, so the end is where the level last stands clear of a quiet close, walked on
    while the seconds after it hold notes, then a tail after that.
    """
    db = p["frame_band_level"][::-1]
    periodic = (p["tick_periodic"] < ac.PERIODIC_DIP)[::-1]
    duration = float(p["duration"])
    settle = int(ac.SETTLE_SECONDS / ac.HOP)
    window = int(1.0 / ac.HOP)
    closing = np.median(db[settle:settle + window])
    if np.median(db) - closing < ac.LEAD_GAP_DB:
        return duration
    above = db > closing + ac.RISE_DB
    above[:settle] = False
    held = np.convolve(above, np.ones(window), "valid") / window
    if not (held >= ac.RISE_SHARE).any():
        return duration
    i = int(np.argmax(held >= ac.RISE_SHARE))
    i += int(np.argmax(above[i:]))
    seconds = i * ac.HOP
    if walk:
        frame = min(int(seconds / TICK), len(periodic))
        reach = int(ac.WALK_SECONDS / TICK)
        while frame > 0 and periodic[max(0, frame - reach):frame].mean() >= ac.WALK_PERIODIC_SHARE:
            frame -= 1
        seconds = min(seconds, frame * TICK)
    return min(duration, duration - max(0.0, seconds - ac.LEAD_SECONDS))


QUIET = ("silence", "end", "applause", "stage_sounds", "stage_speaking")


def salami_end(song):
    """(truth, found) for a SALAMI song: the music ends where its closing silence or applause begins."""
    rows = salami.sections(song)
    i = len(rows)
    while i > 0 and rows[i - 1][1].lower() in QUIET:
        i -= 1
    try:
        p = wp.load(f"salami-{song}")
    except FileNotFoundError:
        return None
    truth = rows[i][0] if i < len(rows) else float(p["duration"])
    return truth, music_end(p), float(p["duration"])


def ends():
    songs = salami.available()
    for walk in (False, True):
        with ProcessPoolExecutor(8) as pool:
            res = [r for r in pool.map(salami_end, songs) if r]
        early = np.array([t - e for t, e, _ in res])
        cut = sum(1 for t, e, d in res if d - t > 1.0)
        print(f"SALAMI n = {len(res)} ({cut} with a quiet close), walk {walk}: truth minus end 5/50/95% "
              f"{np.percentile(early, [5, 50, 95]).round(2)}, early by more than 1 s {int((early < -1).sum())}, "
              f"3 s {int((early < -3).sum())}, worst {early.min():.1f}")
    for song in bd.REFERENCES:
        p = wp.load(f"{song}.capture")
        print(f"  {song:10} end {music_end(p):6.1f} of {float(p['duration']):6.1f}")


def spans(p, end_cut=False, join_edges=False, quiet_db=None):
    """[bd.named_spans] with the cures: the sections cut at the music's end, runs of one edge name joined, and a
    section [quiet_db] below the song's median band level joined to its neighbor."""
    f = bd.features(p)
    beats = p["beat_times"]
    first = int(np.searchsorted(beats, float(p["start"])))
    last = len(beats)
    if end_cut:
        last = int(np.searchsorted(beats, music_end(p)))
    peaks = barsnap.snapped(f, sg.peaks(bd.novelty(f), 16), "near contrast")
    edges = [first] + sorted({b for b in peaks if first + 4 <= b < last - 4}) + [last]
    if quiet_db is not None:
        band = p["frame_band_level"]
        median = np.median(band[int(beats[first] / ac.HOP):int((beats[last - 1]) / ac.HOP)])
        level = [np.median(band[int(beats[a] / ac.HOP):int(beats[min(b, len(beats) - 1)] / ac.HOP) + 1])
                 for a, b in zip(edges[:-1], edges[1:])]
        keep = [0] + [i for i in range(1, len(edges) - 1)
                      if level[i - 1] - median > -quiet_db and level[i] - median > -quiet_db] + [len(edges) - 1]
        edges = [edges[i] for i in keep]
    letters = bd.letters_by_alignment(f, edges, 1.5)
    end = lambda e: float(beats[e]) if e < len(beats) else float(p["duration"])
    spans_ = [(float(beats[a]), end(e)) for a, e in zip(edges[:-1], edges[1:])]
    names = sn.name_sections([dict(bars=sn.bars_of(a, b, p["bpm"]), group=g) for (a, b), g in zip(spans_, letters)],
                             edge_runs=True)
    out = [(a, b, n) for (a, b), n in zip(spans_, names)]
    if join_edges:
        joined = []
        for a, b, n in out:
            if joined and n in ("Intro", "Outro") and joined[-1][2] == n:
                joined[-1] = (joined[-1][0], b, n)
            else:
                joined.append((a, b, n))
        out = joined
    return out


CURES = {
    "v0": {},
    "end cut": dict(end_cut=True),
    "edges joined": dict(join_edges=True),
    "end cut, edges joined": dict(end_cut=True, join_edges=True),
    "quiet 15 dB": dict(quiet_db=15.0),
    "all, quiet 15 dB": dict(end_cut=True, join_edges=True, quiet_db=15.0),
}


def truth_of(song):
    with open(os.path.join(ROOT, "refs", f"{song}.truth.json")) as f:
        t = json.load(f)
    secs = t["sections"]
    plain = lambda name: name.rsplit(" ", 1)[0] if name[-1].isdigit() else name
    return t, [(s["capture"], (secs[i + 1]["capture"] if i + 1 < len(secs) else 1e9), plain(s["name"]))
               for i, s in enumerate(secs)]


def score_reference(args):
    song, cure = args
    p = bd.profile(f"{song}.capture")
    t, truth = truth_of(song)
    out = spans(p, **CURES[cure])
    bar = 240 / t["bpm"]
    est = np.array([a for a, _, _ in out[1:]])
    ref = np.array([a for a, _, _ in truth[1:]])
    return dict(song=song, names=sn.score(truth, out), count=len(out), true=len(truth),
                half=sg.hit_f(est, ref, bar / 2)[0], bar=sg.hit_f(est, ref, bar * 1.5)[0],
                sections=" ".join(f"{n[:2]}{a:.0f}" for a, _, n in out))


def score_salami(args):
    song, cure = args
    truth = sn.salami_truth(song)
    if not truth or len(truth) < 2:
        return None
    p = bd.profile(f"salami-{song}")
    out = spans(p, **CURES[cure])
    return sn.score(truth, out), len(out) - len(truth)


def main():
    import devset
    songs = devset.songs()
    for cure in CURES:
        with ProcessPoolExecutor(8) as pool:
            sal = [r for r in pool.map(score_salami, [(s, cure) for s in songs]) if r]
            refs = list(pool.map(score_reference, [(s, cure) for s in bd.REFERENCES]))
        print(f"{cure:24} SALAMI names {np.mean([r[0] for r in sal]):.3f} extra {np.mean([r[1] for r in sal]):+.1f} | "
              + " ".join(f"{r['song']} {r['names']:.2f} {r['count']}/{r['true']} {r['half']:.2f}/{r['bar']:.2f}"
                         for r in refs), flush=True)
        if "-v" in sys.argv:
            for r in refs:
                print("   ", r["song"], r["sections"])


if __name__ == "__main__":
    ends() if sys.argv[1:2] == ["ends"] else main()
