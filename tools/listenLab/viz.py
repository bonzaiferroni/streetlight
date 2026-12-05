"""A picture of the section mapping for one SALAMI song: its self-similarity over beats, the boundary novelty, and the
annotator's sections above the estimated ones, letters by color."""

import sys
import warnings

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
import numpy as np  # noqa: E402
from scipy.cluster.vq import kmeans2  # noqa: E402
from scipy.ndimage import median_filter  # noqa: E402

import laplacian as lp  # noqa: E402
import salami  # noqa: E402
import segment as sg  # noqa: E402

warnings.filterwarnings("ignore")
PALETTE = ["#4e79a7", "#f28e2b", "#59a14f", "#e15759", "#b07aa1", "#76b7b2", "#edc948", "#9c755f", "#bab0ac"]


def z(x):
    return (x - x.mean()) / (x.std() + 1e-9)


def estimate(f, k=3):
    s = sg.ssm(f, 8, 0.5)
    rec = lp.recurrence(f["chroma"])
    nov = z(sg.novelty(s, 32)) + z(sg.structural_novelty(rec, 8))
    peaks = sg.peaks(nov, 16)
    vecs = lp.embed(f)[:, :k]
    vecs = vecs / (np.linalg.norm(vecs, axis=1, keepdims=True) + 1e-9)
    edges = [0] + peaks + [len(f["beats"])]
    means = np.array([vecs[a:max(a + 1, e)].mean(0) for a, e in zip(edges[:-1], edges[1:])])
    _, groups = kmeans2(means, min(k, len(means)), minit="++", seed=0)
    order = {}
    letters = [order.setdefault(g, chr(65 + len(order))) for g in groups]
    return s, nov, peaks, edges, letters


def lane(ax, spans, title):
    colors = {}
    for start, end, label in spans:
        if label.lower() in ("silence", "end"):
            continue
        base = label.rstrip("'")
        color = colors.setdefault(base, PALETTE[len(colors) % len(PALETTE)])
        ax.axvspan(start, end, color=color, alpha=0.85, lw=0)
        ax.text((start + end) / 2, 0.5, label, ha="center", va="center", fontsize=8, color="white", weight="bold")
    ax.set_yticks([])
    ax.set_ylabel(title, rotation=0, ha="right", va="center", fontsize=9)


def draw(song, out_path):
    f = dict(np.load(f"{sg.sections.CACHE}/{song}.npz"))
    ref = salami.uppercase(song, 1)
    title = next(r for r in salami.index() if r["SONG_ID"] == song)
    s, nov, peaks, edges, letters = estimate(f)
    beats = f["beats"]
    duration = float(f["duration"])
    fig = plt.figure(figsize=(9, 11))
    grid = fig.add_gridspec(4, 1, height_ratios=[8, 1.4, 0.6, 0.6], hspace=0.12)
    ax = fig.add_subplot(grid[0])
    ax.imshow(s, cmap="magma", origin="upper", extent=[beats[0], beats[-1], beats[-1], beats[0]], aspect="auto")
    for p in peaks:
        ax.axvline(beats[p], color="cyan", lw=0.8, alpha=0.8)
        ax.axhline(beats[p], color="cyan", lw=0.8, alpha=0.8)
    ax.set_title(f"{title['TITLE']} — {title['ARTIST']} (SALAMI {song})", fontsize=11)
    ax.set_xlim(0, duration)
    ax.set_ylim(duration, 0)
    ax.set_xticklabels([])
    ax.set_ylabel("seconds")
    axn = fig.add_subplot(grid[1], sharex=ax)
    axn.plot(beats, nov, color="#333", lw=0.8)
    for p in peaks:
        axn.axvline(beats[p], color="cyan", lw=0.8)
    axn.set_ylabel("novelty", fontsize=9)
    axn.set_yticks([])
    axr = fig.add_subplot(grid[2], sharex=ax)
    times = [t for t, _ in ref] + [duration]
    lane(axr, [(times[i], times[i + 1], label) for i, (_, label) in enumerate(ref)], "annotator")
    axe = fig.add_subplot(grid[3], sharex=ax)
    stamps = [beats[e] if e < len(beats) else duration for e in edges]
    lane(axe, [(stamps[i], stamps[i + 1], letters[i]) for i in range(len(letters))], "estimated")
    axe.set_xlabel("seconds")
    for a in (axn, axr):
        plt.setp(a.get_xticklabels(), visible=False)
    fig.savefig(out_path, dpi=110, bbox_inches="tight")


if __name__ == "__main__":
    draw(sys.argv[1], sys.argv[2])
