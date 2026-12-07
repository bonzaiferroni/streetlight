"""Music Profiles: what a song is known or heard to hold, shaped like a `MusicSheet`, each fact with its source and
certainty, for the lab to read a song from and compare against.

    python musicprofile.py new-slang          # writes refs/new-slang.profile.json from the chart and truth
    python musicprofile.py new-slang heard    # and profiles/new-slang.capture.heard.json, then the two compared

A fact is `{"value": ..., "source": ..., "certainty": ...}`: source one of `chart`, `official audio`, `lab`, and
certainty `high`, `medium` or `low`.
"""

import json
import os
import sys

import bounds
import sectionnames as sn
import waveprofile as wp

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")


def fact(value, source, certainty="high"):
    return dict(value=value, source=source, certainty=certainty)


def truth_profile(song):
    with open(os.path.join(ROOT, "refs", f"{song}.chart.json")) as f:
        chart = json.load(f)
    with open(os.path.join(ROOT, "refs", f"{song}.truth.json")) as f:
        truth = json.load(f)
    by_chart = "sections" in chart
    bound_source = "official audio" if by_chart else "ear"
    sections = []
    for i, s in enumerate(truth["sections"]):
        section = dict(
            name=fact(s["name"], "chart" if by_chart else "ear"),
            start=fact(round(s["capture"], 2), bound_source, "medium"),
            bars=fact(s["bars"], bound_source, "medium"),
        )
        if by_chart:
            section["chords"] = fact(chart["sections"][i][1].split(), "chart", "medium")
        sections.append(section)
    if by_chart:
        chords = sorted({c for _, text in chart["sections"] for c in text.split()})
    else:
        chords = chart["chords"].split(", ")[0].split()
    music = dict(
        bpm=fact(chart["bpm"], "chart") if "bpm" in chart else fact(round(truth["bpm"], 1), "official audio", "medium"),
        time=fact(f"{chart['meter']}/4", "chart"),
        chords=fact(chords, "chart"),
        start=fact(round(truth["capture_start"], 2), "official audio"),
        capture_offset=fact(round(truth["offset"], 2), "official audio"),
    )
    if chart.get("capo"):
        music["capo"] = fact(chart["capo"], "chart")
    return dict(
        song=song,
        files=dict(capture=chart["capture"], official=chart["official"], chart=chart["chart"]),
        music=music,
        sections=sections,
    )


def heard_profile(clip, method="baseline"):
    p = wp.load(clip)
    beats = p["beat_times"]
    edges, letters = bounds.METHODS[method](p)
    spans = [(float(beats[a]), float(beats[e]) if e < len(beats) else float(p["duration"]))
             for a, e in zip(edges[:-1], edges[1:])]
    secs = [dict(bars=sn.bars_of(a, b, p["bpm"]), group=g) for (a, b), g in zip(spans, letters)]
    names = sn.numbered(sn.name_sections(secs))
    return dict(
        clip=clip,
        method=method,
        music=dict(
            bpm=fact(round(float(p["bpm"]), 1), "lab", "medium"),
            start=fact(round(float(p["start"]), 2), "lab", "medium"),
        ),
        sections=[dict(name=fact(n, "lab", "low"), start=fact(round(a, 2), "lab", "medium"),
                       bars=fact(round(s["bars"], 2), "lab", "medium"), group=fact(s["group"], "lab", "medium"))
                  for n, (a, _), s in zip(names, spans, secs)],
    )


def compare(truth, heard):
    """Prints each fact the two profiles share, side by side."""
    for key in ("bpm", "start"):
        print(f"  {key:8} truth {truth['music'][key]['value']!s:>8}  heard {heard['music'][key]['value']!s:>8}")
    print("  sections, truth | heard:")
    t, h = truth["sections"], heard["sections"]
    for i in range(max(len(t), len(h))):
        left = f"{t[i]['name']['value']:15} {t[i]['start']['value']:7.1f}" if i < len(t) else " " * 23
        right = f"{h[i]['name']['value']:15} {h[i]['start']['value']:7.1f}" if i < len(h) else ""
        print(f"    {left} | {right}")


def main(song, heard=False):
    truth = truth_profile(song)
    with open(os.path.join(ROOT, "refs", f"{song}.profile.json"), "w") as f:
        json.dump(truth, f, indent=2)
    if heard:
        clip = f"{song}.capture"
        h = heard_profile(clip)
        with open(os.path.join(ROOT, "profiles", f"{clip}.heard.json"), "w") as f:
            json.dump(h, f, indent=2)
        compare(truth, h)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:] == ["heard"])
