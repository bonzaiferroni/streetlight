"""Names for sections by their place in the song: Intro, Verse, Chorus, Bridge, Instrumental and Outro, numbered
where a name repeats, scored against SALAMI's function labels and the New Slang reference.

    python sectionnames.py           # SALAMI, on its own sections and on the lab's, and New Slang
"""

import json
import os
import re
from collections import Counter
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import salami

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")
FUNCTIONS = {
    "intro": "Intro", "verse": "Verse", "chorus": "Chorus", "bridge": "Bridge", "pre-chorus": "Bridge",
    "solo": "Instrumental", "instrumental": "Instrumental", "interlude": "Instrumental", "break": "Instrumental",
    "outro": "Outro", "coda": "Outro", "fade-out": "Outro",
}
SKIP = {"silence", "end", "applause", "stage_sounds", "stage_speaking"}
SHORT_BARS = 8


def name_sections(sections, short_bars=SHORT_BARS, instrumental_by_intro=True, edges_always=True, edge_runs=False):
    """A name for each of [sections], dicts of `bars` and `group`, the group shared by sections that sound alike."""
    n = len(sections)
    groups = [s["group"] for s in sections]
    counts = Counter(groups)
    short = [s["bars"] <= short_bars for s in sections]
    names = [None] * n
    if n == 1:
        return ["Verse"]
    inner = groups[1:-1]
    if edges_always and n >= 4:
        names[0], names[-1] = "Intro", "Outro"
        if edge_runs:
            # edge material: a group heard only within the first two and last two sections, as an intro and outro
            # that play the same thing; the intro and outro run on through it
            edge = {g for g in groups if all(i < 2 or i >= n - 2 for i, h in enumerate(groups) if h == g)}
            i = 1
            while i < n - 2 and groups[i] in edge:
                names[i] = "Intro"
                i += 1
            j = n - 2
            while j > i and groups[j] in edge:
                names[j] = "Outro"
                j -= 1
    else:
        if short[0] or groups[0] not in inner:
            names[0] = "Intro"
        if n > 2 and (short[-1] or groups[-1] == groups[0] or groups[-1] not in inner):
            names[-1] = "Outro"
    open_ = [i for i in range(n) if names[i] is None]
    # a short section that always comes just before the same repeated section leads into a chorus
    for g in dict.fromkeys(groups[i] for i in open_):
        at = [i for i in open_ if groups[i] == g]
        follows = {groups[i + 1] if i + 1 < n else None for i in at}
        if all(short[i] for i in at) and len(follows) == 1:
            c = follows.pop()
            if c is not None and c != g and counts[c] >= 2:
                for i in at:
                    names[i] = "Bridge"
                for i in range(n):
                    if groups[i] == c and names[i] is None:
                        names[i] = "Chorus"
    repeated = [g for g in dict.fromkeys(groups[i] for i in open_) if counts[g] >= 2]
    taken = {groups[i]: names[i] for i in range(n) if names[i] in ("Verse", "Chorus", "Bridge")}
    for role in ("Verse", "Chorus"):
        if role in taken.values():
            continue
        g = next((g for g in repeated if g not in taken), None)
        if g is not None:
            taken[g] = role
    for i in range(n):
        if names[i] is not None:
            continue
        if groups[i] in taken:
            names[i] = taken[groups[i]]
        elif instrumental_by_intro and names[0] == "Intro" and groups[i] == groups[0]:
            names[i] = "Instrumental"
        else:
            names[i] = "Bridge" if short[i] else "Instrumental"
    return names


def numbered(names):
    """[names] with a number after each that occurs more than once, counting from 1: Verse 1, Verse 2."""
    counts, seen = Counter(names), Counter()
    out = []
    for name in names:
        seen[name] += 1
        out.append(f"{name} {seen[name]}" if counts[name] > 1 and name not in ("Intro", "Outro") else name)
    return out


def salami_truth(song):
    """SALAMI's sections of [song] as (start, end, our name or None, letter), runs of one function joined."""
    functions = salami.sections(song)
    letters = salami.uppercase(song)
    if not functions or not letters:
        return None
    by_time = {}
    for t, label in functions:
        key = label.lower()
        if key in FUNCTIONS or key in SKIP or key in ("verse", "no_function", "transition", "post-chorus", "head",
                                                      "theme", "main_theme", "pre-verse", "variation", "voice"):
            by_time.setdefault(round(t, 2), key)
    rows = sorted(by_time.items())
    out = []
    for (t, key), (end, _) in zip(rows, rows[1:] + [(None, None)]):
        if key in SKIP or end is None:
            continue
        letter = next((re.sub(r"[^A-Z]", "", lab) for lt, lab in reversed(letters) if lt <= t + 0.05), "?")
        name = FUNCTIONS.get(key)
        if out and out[-1][2] == name and out[-1][3] == letter:
            out[-1] = (out[-1][0], end, name, letter)
        else:
            out.append((t, end, name, letter))
    # crowd and stage noise before and after the music, which the start of a recording's music leaves out
    while out and out[0][3] == "Z":
        out.pop(0)
    while out and out[-1][3] == "Z":
        out.pop()
    return out


def score(truth, predicted):
    """The share of the time [truth] names whose name [predicted], (start, end, name) each, agrees with."""
    agree = total = 0.0
    for a, b, name, *_ in truth:
        if name is None:
            continue
        for c, d, guess in predicted:
            overlap = max(0.0, min(b, d) - max(a, c))
            total += overlap
            agree += overlap * (guess == name)
    return agree / total if total else None


def bars_of(start, end, bpm):
    return (end - start) * bpm / 60 / 4


def on_truth(song, **kw):
    truth = salami_truth(song)
    if not truth or len(truth) < 2:
        return None
    cache = np.load(os.path.join(salami.DATA, "features", song + ".npz"))
    bpm = float(cache["bpm"])
    sections = [dict(bars=bars_of(a, b, bpm), group=letter) for a, b, _, letter in truth]
    names = name_sections(sections, **kw)
    return score(truth, [(a, b, nm) for (a, b, *_), nm in zip(truth, names)]), truth, names


def on_detected(song, **kw):
    import songsim as ss
    truth = salami_truth(song)
    if not truth or len(truth) < 2:
        return None
    cache = np.load(os.path.join(salami.DATA, "features", song + ".npz"))
    f = dict(chroma=cache["chroma"], mfcc=cache["mfcc"], beats=cache["beats"])
    beats, bpm = f["beats"], float(cache["bpm"])
    peaks, letters = ss.find_sections(f, 3)
    peaks, letters = ss.merge_runs(peaks, letters)
    edges = [0] + list(peaks) + [len(beats) - 1]
    spans = [(beats[a], beats[e]) for a, e in zip(edges[:-1], edges[1:])]
    sections = [dict(bars=bars_of(a, b, bpm), group=g) for (a, b), g in zip(spans, letters)]
    names = name_sections(sections, **kw)
    return score(truth, [(a, b, nm) for (a, b), nm in zip(spans, names)])


def baseline(song):
    truth = salami_truth(song)
    if not truth or len(truth) < 2:
        return None
    end = truth[-1][1]
    return score(truth, [(0, end, "Verse")])


def main():
    songs = salami.available()
    with ProcessPoolExecutor(8) as pool:
        base = [r for r in pool.map(baseline, songs) if r is not None]
        truth = [r for r in pool.map(on_truth, songs) if r is not None]
        detected = [r for r in pool.map(on_detected, songs) if r is not None]
    print(f"SALAMI, n = {len(truth)}: all Verse {np.mean(base):.3f}, positional names on SALAMI's sections "
          f"{np.mean([r[0] for r in truth]):.3f}, on the lab's sections {np.mean(detected):.3f}")
    confusion = Counter()
    for _, t, names in truth:
        for (a, b, name, _), guess in zip(t, names):
            if name:
                confusion[(name, guess)] += b - a
    for name in ("Intro", "Verse", "Chorus", "Bridge", "Instrumental", "Outro"):
        row = {g: confusion[(name, g)] for g in ("Intro", "Verse", "Chorus", "Bridge", "Instrumental", "Outro")}
        total = sum(row.values()) or 1
        print(f"  {name:13}" + " ".join(f"{g[:5]} {v / total:4.2f}" for g, v in row.items()))
    with open(os.path.join(ROOT, "refs", "new-slang.truth.json")) as f:
        ref = json.load(f)
    groups = {"Intro": "A", "Verse": "B", "Chorus": "C", "Instrumental": "D", "Outro": "A"}
    secs = [dict(bars=s["bars"], group=groups[s["name"].split()[0]]) for s in ref["sections"]]
    print("New Slang, its own sections:", ", ".join(numbered(name_sections(secs))))


if __name__ == "__main__":
    main()
