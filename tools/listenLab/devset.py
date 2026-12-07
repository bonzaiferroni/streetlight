"""The dev set: a fixed sample of SALAMI songs for quick runs, stratified by how many large sections a song has and
whether it is in verse and chorus form, written once to `data/listen/refs/dev.json`. The reference sets join every
run on their own; the full set runs at milestones.

    python devset.py [size]
"""

import json
import os
import random
import sys

import numpy as np

import salami
import sectionnames as sn

PATH = os.path.join(os.path.dirname(__file__), "../../data/listen/refs/dev.json")


def songs():
    """The dev set's SALAMI song ids."""
    with open(PATH) as f:
        return json.load(f)["salami"]


def build(size=24, seed=7):
    rows = []
    for song in salami.available():
        truth = sn.salami_truth(song)
        letters = salami.uppercase(song)
        if not truth or not letters:
            continue
        pop = {"Verse", "Chorus"} <= {name for _, _, name, _ in truth}
        rows.append((song, len(truth), pop))
    counts = np.array([n for _, n, _ in rows])
    cuts = np.percentile(counts, [33, 67])
    strata = {}
    for song, n, pop in rows:
        strata.setdefault((int(np.searchsorted(cuts, n)), pop), []).append(song)
    rng = random.Random(seed)
    per = size // len(strata)
    picked = sorted(s for group in strata.values() for s in rng.sample(sorted(group), min(per, len(group))))
    with open(PATH, "w") as f:
        json.dump(dict(seed=seed, strata={f"{k[0]}-{'pop' if k[1] else 'other'}": len(v) for k, v in strata.items()},
                       salami=picked), f, indent=2)
    return picked


if __name__ == "__main__":
    print(build(int(sys.argv[1]) if len(sys.argv) > 1 else 24))
