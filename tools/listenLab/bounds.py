"""Section bounds and letters, method against method, read from Waveform Profiles: SALAMI's large-scale sections
(hit F within 0.5 s and 3 s, pairwise label F) and New Slang's truth (hits within a bar).

    python bounds.py [full] [method...]     # the dev set, or every SALAMI song with `full`
"""

import json
import os
from collections import Counter
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from scipy.cluster.vq import kmeans2

import laplacian as lp
import salami
import segment as sg
import songsim as ss
import waveprofile as wp

ROOT = os.path.join(os.path.dirname(__file__), "../../data/listen")


def profile(name):
    """The Waveform Profile [name] with its derived arrays, worked out once and kept beside it: the Foote novelty
    (32 beats), the structural novelty and the first 10 dimensions of the Laplacian embedding."""
    p = wp.load(name)
    p["name"] = name
    path = os.path.join(wp.PROFILES, name + ".derived.npz")
    if not os.path.exists(path):
        f = features(p, cached=False)
        np.savez_compressed(path, foote=sg.novelty(sg.ssm(f, 8, 0.5), 32),
                            structural=sg.structural_novelty(lp.recurrence(f["chroma"]), 8),
                            embed=lp.embed(f)[:, :10])
    with np.load(path) as d:
        p.update({f"derived_{k}": d[k] for k in d.files})
    return p


def features(p, cached=True):
    """The profile [p] as the dict the lab's section code reads, with its derived arrays when it has them."""
    f = dict(chroma=p["beat_chroma"] + p["beat_bass"], treble=p["beat_chroma"], bass=p["beat_bass"],
             mfcc=p["beat_mfcc"], beats=p["beat_times"])
    if cached:
        f.update({k[len("derived_"):]: v for k, v in p.items() if k.startswith("derived_")})
    return f


def downbeats(p):
    n = len(p["beat_times"])
    return list(range(int(p["phase"]) % 4, n, 4))


def z(x):
    return (x - np.nanmean(x)) / (np.nanstd(x) + 1e-9)


def novelty(f, half=32):
    foote = f["foote"] if half == 32 and "foote" in f else sg.novelty(sg.ssm(f, 8, 0.5), half)
    structural = f["structural"] if "structural" in f else sg.structural_novelty(lp.recurrence(f["chroma"]), 8)
    return z(foote) + z(structural)


def letters_by_kmeans(f, edges, k=3, join=0.4):
    """A letter per segment between [edges]: k-means of each segment's mean Laplacian embedding, close centers joined."""
    vecs = (f["embed"] if "embed" in f and k <= f["embed"].shape[1] else lp.embed(f))[:, :k]
    vecs = vecs / (np.linalg.norm(vecs, axis=1, keepdims=True) + 1e-9)
    means = np.array([vecs[a:max(a + 1, e)].mean(0) for a, e in zip(edges[:-1], edges[1:])])
    if len(means) < 2:
        return ["A"] * len(means)
    cent, groups = kmeans2(means, min(k, len(means)), minit="++", seed=0)
    # centers within [join] share a letter
    parent = list(range(len(cent)))
    for i in range(len(cent)):
        for j in range(i):
            if np.linalg.norm(cent[i] - cent[j]) < join:
                parent[i] = parent[j]
    order = {}
    return [order.setdefault(parent[g], chr(65 + len(order))) for g in groups]


# --- methods: each returns (bound beat indices, a letter per segment) ---------------------------------------------

def unmerged(snap="near contrast", spread=16, half=32, k=3, join=0.4):
    """Every snapped novelty peak kept as a bound, lettered by k-means, neighbors of one letter left apart."""
    def method(p):
        import barsnap
        f = features(p)
        peaks = sg.peaks(novelty(f, half), spread)
        if snap:
            peaks = barsnap.snapped(f, peaks, snap)
        edges = [0] + sorted({b for b in peaks if 0 < b < len(f["beats"])}) + [len(f["beats"])]
        return edges, letters_by_kmeans(f, edges, k, join)
    return method


def dp_unmerged(**kw):
    def method(p):
        edges, _ = dp_bounds(p, **kw)
        return edges, letters_by_kmeans(features(p), edges)
    return method


def baseline(p):
    """The shipped shape: Foote and structural novelty peaks, snapped to the most contrasting downbeat within half a
    bar, lettered by k-means."""
    import barsnap
    f = features(p)
    peaks = sg.peaks(novelty(f), 16)
    peaks = barsnap.snapped(f, peaks, "near contrast")
    edges = [0] + [b for b in peaks if 0 < b < len(f["beats"])] + [len(f["beats"])]
    letters = letters_by_kmeans(f, edges)
    return merge(edges, letters)


def merge(edges, letters):
    """Adjacent segments of one letter joined."""
    kept, out = [edges[0]], []
    for e, letter in zip(edges[1:], letters):
        if out and out[-1] == letter:
            kept[-1] = e
        else:
            out.append(letter)
            kept.append(e)
    return kept, out


def bar_novelty(p, f, half_bars=8):
    """Novelty read on downbeats: the Foote kernel and structural novelty, each at its downbeat."""
    nov = novelty(f, half=half_bars * 4)
    return downbeats(p), nov


def dp_bounds(p, prior=0.5, cost=1.0, lengths=(4, 8, 12, 16), max_bars=32, half_bars=8):
    """Bounds on downbeats chosen together: the novelty at each bound, less a cost per section, plus a prior for
    sections of [lengths] bars."""
    f = features(p)
    downs, nov = bar_novelty(p, f, half_bars)
    n = len(f["beats"])
    points = [0] + [d for d in downs if 0 < d < n] + [n]
    score = np.full(len(points), -np.inf)
    back = np.zeros(len(points), int)
    score[0] = 0.0
    for j in range(1, len(points)):
        gain = (nov[points[j]] if points[j] < n else 0.0) - cost
        for i in range(max(0, j - max_bars - 1), j):
            bars = round((points[j] - points[i]) / 4)
            if bars < 2 and i > 0 and j < len(points) - 1:
                continue
            bonus = prior if bars in lengths else 0.0
            s = score[i] + gain + bonus
            if s > score[j]:
                score[j], back[j] = s, i
    edges, j = [n], len(points) - 1
    while j > 0:
        j = back[j]
        edges.append(points[j])
    edges = sorted(set(edges))
    return merge(edges, letters_by_kmeans(f, edges))


def step(values, half=8):
    """How far the mean of [values] over the [half] beats from each beat lies from the mean over the [half] before."""
    v = np.nan_to_num(values, nan=np.nanmean(values))
    c = np.concatenate([[0.0], np.cumsum(v)])
    n = len(v)
    out = np.zeros(n)
    for i in range(half, n - half):
        out[i] = abs((c[i + half] - c[i]) - (c[i] - c[i - half])) / half
    return out


def cue_novelty(p, half=8):
    """Steps in level (dB) and in the share of periodic ticks, each standardized."""
    level = 10 * np.log10(np.maximum(p["beat_level"], 1e-12))
    return z(step(level, half)), z(step(p["beat_periodic"], half))


def peaks_bounds(p, curve, snap=True, letters=None):
    import barsnap
    f = features(p)
    peaks = sg.peaks(curve, 16)
    if snap:
        peaks = barsnap.snapped(f, peaks, "near contrast")
    edges = [0] + [b for b in peaks if 0 < b < len(f["beats"])] + [len(f["beats"])]
    return merge(edges, (letters or letters_by_kmeans)(f, edges) if letters is None or callable(letters) else letters)


def with_cues(level_weight=0.5, periodic_weight=0.5, half=8):
    def method(p):
        f = features(p)
        lv, per = cue_novelty(p, half)
        return peaks_bounds(p, novelty(f) + level_weight * lv + periodic_weight * per)
    return method


def alignment_matrix(f, edges, reach=8, smooth=1):
    """How alike each pair of segments between [edges] is: the mean similarity of their beats aligned at the best
    offset within [reach] beats, over the length of the shorter."""
    s = sg.ssm(f, smooth, 0.5)
    n = len(s)
    segs = list(zip(edges[:-1], edges[1:]))
    k = len(segs)
    m = np.eye(k)
    for i in range(k):
        for j in range(i):
            (a0, a1), (b0, b1) = segs[i], segs[j]
            span = min(a1 - a0, b1 - b0)
            best = 0.0
            for d in range(-reach, reach + 1):
                # a window laid over the other's own beats would match itself
                if b0 + d < a0 + span and a0 < b0 + d + span:
                    continue
                lag = b0 + d - a0
                diag = np.diagonal(s, lag)
                lo = a0 - max(0, -lag)
                part = diag[max(0, lo):max(0, lo + span)]
                if len(part) >= span / 2:
                    best = max(best, float(part.mean()))
            m[i, j] = m[j, i] = best
    return m


def letters_by_alignment(f, edges, z_threshold=1.5, min_ratio=0.5, absolute=None, near_z=None):
    """
    A letter per segment between [edges]: two segments share one when their alignment stands [z_threshold] spreads
    above the song's typical pair (or above [absolute]), and the shorter is at least [min_ratio] of the longer, so a
    section shares a letter only with one that covers it.
    """
    m = alignment_matrix(f, edges)
    k = len(m)
    off = m[~np.eye(k, dtype=bool)]
    threshold = absolute if absolute is not None else off.mean() + z_threshold * off.std() if len(off) else 1.0
    lengths = np.diff(edges)
    parent = list(range(k))

    def find(i):
        while parent[i] != i:
            i = parent[i]
        return i

    for i in range(k):
        for j in range(i):
            if m[i, j] >= threshold and min(lengths[i], lengths[j]) >= min_ratio * max(lengths[i], lengths[j]):
                parent[find(i)] = find(j)
    if near_z is not None and len(off):
        # a segment alike no other joins the group of the one it is most like, when that stands [near_z] above typical
        roots = [find(i) for i in range(k)]
        sizes = Counter(roots)
        for i in range(k):
            if sizes[roots[i]] > 1:
                continue
            row = m[i].copy()
            row[i] = -np.inf
            j = int(np.argmax(row))
            if row[j] >= off.mean() + near_z * off.std():
                parent[find(i)] = find(j)
    order = {}
    return [order.setdefault(find(i), chr(65 + len(order) % 26)) for i in range(k)]


def aligned_letters(cues=False, **kw):
    def method(p):
        f = features(p)
        curve = novelty(f)
        if cues:
            lv, per = cue_novelty(p)
            curve = curve + 0.5 * lv + 0.5 * per
        return peaks_bounds(p, curve, letters=lambda f_, e: letters_by_alignment(f_, e, **kw))
    return method


TRIADS = [(r, q) for q in (4, 3) for r in range(12)]


def beat_chords(p):
    """The likeliest major or minor triad of each beat, by template and bass, as an index into [TRIADS]."""
    c = p["beat_chroma"] + p["beat_bass"]
    c = c / (np.linalg.norm(c, axis=1, keepdims=True) + 1e-9)
    bass = p["beat_bass"] / (p["beat_bass"].sum(axis=1, keepdims=True) + 1e-9)
    temps = np.zeros((24, 12))
    for k, (r, q) in enumerate(TRIADS):
        temps[k, [r, (r + q) % 12, (r + 7) % 12]] = 1 / np.sqrt(3)
    fit = c @ temps.T + 0.5 * bass[:, [r for r, _ in TRIADS]]
    return fit.argmax(axis=1)


def letters_by_chords(p, edges, threshold=0.6, reach=8, min_ratio=0.5):
    """A letter per segment: two share one when their beat chords agree on [threshold] of the shorter's beats at the
    best offset within [reach] beats, the shorter at least [min_ratio] of the longer."""
    ch = beat_chords(p)
    segs = list(zip(edges[:-1], edges[1:]))
    k = len(segs)
    parent = list(range(k))

    def find(i):
        while parent[i] != i:
            i = parent[i]
        return i

    for i in range(k):
        for j in range(i):
            (a0, a1), (b0, b1) = segs[i], segs[j]
            la, lb = a1 - a0, b1 - b0
            if min(la, lb) < min_ratio * max(la, lb):
                continue
            span = min(la, lb)
            idx = np.arange(span)
            best = 0.0
            for d in range(-reach, reach + 1):
                bj = b0 + d + idx
                ok = (bj >= 0) & (bj < len(ch))
                if ok.sum() >= span / 2:
                    best = max(best, float((ch[a0 + idx[ok]] == ch[bj[ok]]).mean()))
            if best >= threshold:
                parent[find(i)] = find(j)
    order = {}
    return [order.setdefault(find(i), chr(65 + len(order) % 26)) for i in range(k)]


def chord_letters(threshold=0.6):
    def method(p):
        return peaks_bounds(p, novelty(features(p)), letters=lambda f_, e: letters_by_chords(p, e, threshold))
    return method


# --- scoring ------------------------------------------------------------------------------------------------------

def salami_truth(song):
    ref = salami.uppercase(song)
    if not ref:
        return None
    starts = [(t, lab) for t, lab in ref if lab.lower() not in ("end", "silence", "z")]
    return starts


def score_salami(args):
    song, method = args
    try:
        p = profile(f"salami-{song}")
    except FileNotFoundError:
        return None
    truth = salami_truth(song)
    if not truth:
        return None
    beats = p["beat_times"]
    edges, letters = METHODS[method](p)
    est = np.array([beats[e] for e in edges[1:-1]])
    ref = sg.ref_boundaries(truth, p["duration"])
    f3, f05 = sg.hit_f(est, ref, 3.0)[0], sg.hit_f(est, ref, 0.5)[0]
    times = np.arange(truth[0][0], p["duration"], 0.5)
    ref_labels = sg.labels_at(times, np.array([t for t, _ in truth]), [lab.rstrip("'") for _, lab in truth])
    est_starts = np.array([beats[e] if e < len(beats) else p["duration"] for e in edges[:-1]])
    est_labels = sg.labels_at(times, est_starts, letters)
    # the signed offset of the nearest estimated bound to each true one within 3 s: positive is late
    offsets = [float(est[np.argmin(np.abs(est - r))] - r) for r in ref if len(est) and np.abs(est - r).min() <= 3]
    return f3, f05, sg.pairwise_f(est_labels, ref_labels), offsets


REFERENCES = ("new-slang", "bruises", "pardon-me")


def score_reference(args):
    """Hits within half a bar and a bar and a half of the reference set [song]'s section starts, past the first."""
    song, method = args
    p = profile(f"{song}.capture")
    with open(os.path.join(ROOT, "refs", f"{song}.truth.json")) as f:
        truth = json.load(f)
    beats = p["beat_times"]
    edges, letters = METHODS[method](p)
    est = np.array([beats[e] for e in edges[1:-1]])
    ref = np.array([s["capture"] for s in truth["sections"][1:]])
    bar = 240 / p["bpm"]
    return song, sg.hit_f(est, ref, bar / 2)[0], sg.hit_f(est, ref, bar * 1.5)[0]


METHODS = {
    **{f"unmerged spread {sp} half {h}": unmerged(spread=sp, half=h) for sp in (8, 12, 16, 24) for h in (16, 24, 32)},
    **{f"unmerged k {k} join {j}": unmerged(k=k, join=j) for k in (3, 4, 5) for j in (0.3, 0.4, 0.6)},
    "unmerged": unmerged(),
    "unmerged nearest": unmerged("nearest"),
    "dp unmerged": dp_unmerged(),
    "dp unmerged cost .5": dp_unmerged(cost=0.5),
    "dp unmerged cost 1.5": dp_unmerged(cost=1.5),
    "dp unmerged prior 1": dp_unmerged(prior=1.0),
    "dp unmerged prior 0": dp_unmerged(prior=0.0),
    "baseline": baseline,
    "dp": dp_bounds,
    "cues .5/.5": with_cues(0.5, 0.5),
    "cues 1/1": with_cues(1.0, 1.0),
    "cues level 1": with_cues(1.0, 0.0),
    "cues periodic 1": with_cues(0.0, 1.0),
    "aligned z1": aligned_letters(z_threshold=1.0),
    "aligned z1.5": aligned_letters(z_threshold=1.5),
    "aligned z2": aligned_letters(z_threshold=2.0),
    "aligned abs .77": aligned_letters(absolute=0.77),
    "chords .5": chord_letters(0.5),
    "chords .6": chord_letters(0.6),
    "chords .7": chord_letters(0.7),
}


def main(methods=None):
    """Scores [methods], or every method, on the dev set, or on every song when the first is `full`."""
    import sys
    methods = methods or (sys.argv[1:] or None)
    full = bool(methods) and methods[0] == "full"
    methods = methods[1:] if full else methods
    import devset
    songs = salami.available() if full else devset.songs()
    for method in methods or METHODS:
        with ProcessPoolExecutor(8) as pool:
            res = [r for r in pool.map(score_salami, [(s, method) for s in songs]) if r]
        a = np.array([r[:3] for r in res])
        offsets = np.concatenate([r[3] for r in res if r[3]])
        with ProcessPoolExecutor(3) as pool:
            refs = list(pool.map(score_reference, [(song, method) for song in REFERENCES]))
        near = " ".join(f"{song} {h:.2f}/{n:.2f}" for song, h, n in refs)
        print(f"{method:18} SALAMI n={len(a)} F3 {a[:, 0].mean():.3f} F0.5 {a[:, 1].mean():.3f} "
              f"pairs {a[:, 2].mean():.3f} late {np.median(offsets):+.2f} | refs half/1.5 bars {near}", flush=True)


if __name__ == "__main__":
    main()


# --- names end to end ---------------------------------------------------------------------------------------------

LETTERINGS = {
    "kmeans join .4": lambda p, f, e: letters_by_kmeans(f, e, 3, 0.4),
    "kmeans join .6": lambda p, f, e: letters_by_kmeans(f, e, 3, 0.6),
    "kmeans k4 join .4": lambda p, f, e: letters_by_kmeans(f, e, 4, 0.4),
    "kmeans no join": lambda p, f, e: letters_by_kmeans(f, e, 3, 0.0),
    "aligned z1": lambda p, f, e: letters_by_alignment(f, e, 1.0),
    "aligned z1.5": lambda p, f, e: letters_by_alignment(f, e, 1.5),
    "aligned z1 ratio .3": lambda p, f, e: letters_by_alignment(f, e, 1.0, min_ratio=0.3),
    "aligned z1.5 near .5": lambda p, f, e: letters_by_alignment(f, e, 1.5, near_z=0.5),
    "aligned z1.5 near 0": lambda p, f, e: letters_by_alignment(f, e, 1.5, near_z=0.0),
    "aligned z1 near .5": lambda p, f, e: letters_by_alignment(f, e, 1.0, near_z=0.5),
    "aligned z1.5 ratio .4": lambda p, f, e: letters_by_alignment(f, e, 1.5, min_ratio=0.4),
    "aligned z1.25": lambda p, f, e: letters_by_alignment(f, e, 1.25),
    "aligned z2": lambda p, f, e: letters_by_alignment(f, e, 2.0),
    "chords .6": lambda p, f, e: letters_by_chords(p, e, 0.6),
}


def named_spans(p, lettering):
    """The sections of [p] from the music's start, bounded by every snapped novelty peak, lettered by [lettering] and
    named by place, as (start, end, name)."""
    import barsnap
    import sectionnames as sn
    f = features(p)
    beats = p["beat_times"]
    first = int(np.searchsorted(beats, float(p["start"])))
    peaks = barsnap.snapped(f, sg.peaks(novelty(f), 16), "near contrast")
    edges = [first] + sorted({b for b in peaks if first + 4 <= b < len(beats)}) + [len(beats)]
    merge_runs = lettering.endswith(" merged")
    letters = LETTERINGS[lettering.removesuffix(" merged")](p, f, edges)
    if merge_runs:
        edges, letters = merge(edges, letters)
    spans = [(float(beats[a]), float(beats[e]) if e < len(beats) else float(p["duration"]))
             for a, e in zip(edges[:-1], edges[1:])]
    names = sn.name_sections([dict(bars=sn.bars_of(a, b, p["bpm"]), group=g) for (a, b), g in zip(spans, letters)],
                             edge_runs=EDGE_RUNS)
    return [(a, b, n) for (a, b), n in zip(spans, names)]


EDGE_RUNS = False


def name_score_salami(args):
    import sectionnames as sn
    song, lettering = args
    truth = sn.salami_truth(song)
    if not truth or len(truth) < 2:
        return None
    return sn.score(truth, named_spans(profile(f"salami-{song}"), lettering))


def name_score_reference(args):
    import sectionnames as sn
    song, lettering = args
    with open(os.path.join(ROOT, "refs", f"{song}.truth.json")) as f:
        t = json.load(f)
    secs = t["sections"]
    plain = lambda name: name.rsplit(" ", 1)[0] if name[-1].isdigit() else name
    truth = [(s["capture"], (secs[i + 1]["capture"] if i + 1 < len(secs) else 1e9), plain(s["name"]))
             for i, s in enumerate(secs)]
    return song, sn.score(truth, named_spans(profile(f"{song}.capture"), lettering))


def names_main(full=False, letterings=None):
    import devset
    songs = salami.available() if full else devset.songs()
    for lettering in letterings or [*LETTERINGS, *(f"{k} merged" for k in LETTERINGS)]:
        with ProcessPoolExecutor(8) as pool:
            sal = [r for r in pool.map(name_score_salami, [(s, lettering) for s in songs]) if r is not None]
            refs = list(pool.map(name_score_reference, [(s, lettering) for s in REFERENCES]))
        print(f"{lettering:22} SALAMI names {np.mean(sal):.3f} | " + " ".join(f"{s} {v:.2f}" for s, v in refs), flush=True)
