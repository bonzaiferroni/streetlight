"""Scores each studio build's analysis exports against the reference sets, so builds can be compared over time.

    python builds.py            # every build in data/listen/output/v<build>/

A build's exports are the studio's "Export Analysis" files of the reference captures, named for the song, as
`New Slang.analysis.json`, each matched to `data/listen/refs/<song>.truth.json` by its name in lowercase with
hyphens. Prints a table per build and a line per song, for the build log in `builds.md`.
"""

import json
import os
import re

import numpy as np

import segment as sg
import sectionnames as sn

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
OUTPUT = os.path.join(ROOT, "output")


def plain(name):
    return re.sub(r" \d+$", "", name)


def score_export(path, song):
    """The metrics of one export against its song's truth, as a dict."""
    with open(path) as f:
        analysis = json.load(f)
    with open(os.path.join(ROOT, "refs", f"{song}.truth.json")) as f:
        truth = json.load(f)
    beats = analysis["beatGrid"]["beatSeconds"] if analysis.get("beatGrid") else []
    end = beats[-1] if beats else 0.0
    sections = analysis.get("sections", [])
    starts = [beats[s["startBeat"]] for s in sections]
    ends = [beats[s["endBeat"]] if s["endBeat"] < len(beats) else end for s in sections]
    names = [plain(s["role"]) for s in sections]
    true_starts = [s["capture"] for s in truth["sections"]]
    true_ends = true_starts[1:] + [1e9]
    bpm = analysis["tempoGuesses"][0]["bpm"] if analysis.get("tempoGuesses") else None
    bar = 240 / truth["bpm"]
    est, ref = np.array(starts[1:]), np.array(true_starts[1:])
    return dict(
        build=analysis.get("build", 0),
        seconds=analysis.get("analysisSeconds"),
        start=(beats[0] - truth["capture_start"]) if beats else None,
        bpm=bpm,
        tempo_ratio=bpm / truth["bpm"] if bpm else None,
        bounds_half_bar=sg.hit_f(est, ref, bar / 2)[0],
        bounds_bar_and_half=sg.hit_f(est, ref, bar * 1.5)[0],
        names=sn.score([(a, b, plain(s["name"])) for a, b, s in zip(true_starts, true_ends, truth["sections"])],
                       list(zip(starts, ends, names))),
        sections=len(sections),
        true_sections=len(truth["sections"]),
    )


def builds():
    """The builds with exports, oldest first, as (build, folder)."""
    found = [(int(d[1:]), os.path.join(OUTPUT, d)) for d in os.listdir(OUTPUT) if re.fullmatch(r"v\d+", d)]
    return sorted(found)


def main():
    for build, folder in builds():
        rows = []
        for name in sorted(os.listdir(folder)):
            if not name.endswith(".analysis.json"):
                continue
            song = name[:-len(".analysis.json")].lower().replace(" ", "-")
            if not os.path.exists(os.path.join(ROOT, "refs", f"{song}.truth.json")):
                continue
            rows.append((song, score_export(os.path.join(folder, name), song)))
        if not rows:
            continue
        mean = lambda key: np.mean([r[key] for _, r in rows if r[key] is not None])
        print(f"v{build}: bounds {mean('bounds_half_bar'):.2f} within half a bar, {mean('bounds_bar_and_half'):.2f} "
              f"within a bar and a half; names {mean('names'):.2f}"
              + (f"; {mean('seconds'):.1f} s an analysis" if any(r["seconds"] for _, r in rows) else ""))
        for song, r in rows:
            print(f"  {song:12} start {r['start']:+.2f} s, tempo {r['bpm']:.1f} ({r['tempo_ratio']:.2f} of truth), "
                  f"sections {r['sections']} of {r['true_sections']}, bounds {r['bounds_half_bar']:.2f}/"
                  f"{r['bounds_bar_and_half']:.2f}, names {r['names']:.2f}"
                  + (f", {r['seconds']:.1f} s" if r["seconds"] else ""))


if __name__ == "__main__":
    main()
