"""Scores of key and tempo guesses against ground truth."""

import numpy as np


def key_relation(guess, truth):
    """exact, fifth, relative, parallel or other, by MIREX's categories."""
    if guess == truth:
        return "exact"
    gt, gm = divmod(guess, 2)
    tt, tm = divmod(truth, 2)
    if gm == tm and (gt - tt) % 12 in (5, 7):
        return "fifth"
    if gm != tm:
        # the relative minor sits 9 semitones above its major
        if (tm == 0 and (gt - tt) % 12 == 9) or (tm == 1 and (gt - tt) % 12 == 3):
            return "relative"
        if gt == tt:
            return "parallel"
    return "other"


MIREX_WEIGHTS = {"exact": 1.0, "fifth": 0.5, "relative": 0.3, "parallel": 0.2, "other": 0.0}


def key_report(results):
    """results: list of (guesses [(key, certainty)], truth key)."""
    relations = [key_relation(g[0][0], t) for g, t in results]
    certainty_on_truth = [dict(g)[t] for g, t in results]
    top3 = [t in [k for k, _ in g[:3]] for g, t in results]
    counts = {r: relations.count(r) / len(results) for r in MIREX_WEIGHTS}
    return dict(
        exact=counts["exact"],
        mirex=sum(MIREX_WEIGHTS[r] * c for r, c in counts.items()),
        top3=float(np.mean(top3)),
        truth_certainty=float(np.mean(certainty_on_truth)),
        log_loss=float(-np.mean(np.log(np.maximum(certainty_on_truth, 1e-9)))),
        top_certainty=float(np.mean([g[0][1] for g, _ in results])),
        relations=counts,
    )


def tempo_relation(bpm, truth, tolerance=0.04):
    for factor, name in ((1, "exact"), (2, "double"), (0.5, "half"), (3, "triple"), (1 / 3, "third"),
                         (1.5, "3/2"), (2 / 3, "2/3")):
        if abs(bpm - truth * factor) <= tolerance * truth * factor:
            return name
    return "other"


def tempo_report(results, tolerance=0.04):
    """results: list of (guesses [(bpm, certainty)], truth bpm)."""
    relations = [tempo_relation(g[0][0], t, tolerance) if g else "other" for g, t in results]
    truth_certainty = [sum(c for b, c in g if abs(b - t) <= tolerance * t) for g, t in results]
    top3 = [any(abs(b - t) <= tolerance * t for b, _ in g[:3]) for g, t in results]
    names = ["exact", "double", "half", "triple", "third", "3/2", "2/3", "other"]
    counts = {n: relations.count(n) / len(results) for n in names}
    return dict(
        acc1=counts["exact"],
        acc2=counts["exact"] + counts["double"] + counts["half"] + counts["triple"] + counts["third"],
        top3=float(np.mean(top3)),
        truth_certainty=float(np.mean(truth_certainty)),
        log_loss=float(-np.mean(np.log(np.maximum(truth_certainty, 1e-9)))),
        top_certainty=float(np.mean([g[0][1] if g else 0 for g, _ in results])),
        relations={k: v for k, v in counts.items() if v},
    )


def show(name, report):
    flat = {k: (round(v, 3) if isinstance(v, float) else {a: round(b, 3) for a, b in v.items()})
            for k, v in report.items()}
    print(name, flat)
