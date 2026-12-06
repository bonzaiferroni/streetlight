"""Beat followers compared on every song: error of the band's committed beats against the performer's."""
import sys

import numpy as np

import ear
import follow as fl
import songs

CACHE = {}


def capture():
    """The real capture after a lead-in at 106, with the studio's batch beat grid standing in for truth."""
    import json
    import soundfile as sf
    x, _ = sf.read("../../data/band/captured/at-the-bottom.wav", dtype="float32")
    lead = 8 * 60 / 106
    x = np.concatenate([np.zeros(int(lead * 22050), np.float32), x])
    grid = json.load(open("../../data/listen/captured/At The Bottom Of Everything listen 4.analysis-6.json"))["beatGrid"]
    beats = [lead + b for b in grid["beatSeconds"]]
    truth = {"uiBpm": 106, "beatsPerBar": 4, "leadIn": lead, "beats": beats, "end": beats[-1]}
    return type("P", (), {"truth": truth})(), ear.hear(x)


def heard_of(name):
    if name == "capture" and name not in CACHE:
        CACHE[name] = capture()
    if name not in CACHE:
        p = songs.perform(songs.SONGS[name])
        CACHE[name] = (p, ear.hear(p.samples))
    return CACHE[name]


def evaluate(make, names=tuple(songs.SONGS) + ("capture",)):
    rows = []
    for name in names:
        p, h = heard_of(name)
        t = p.truth
        clock = make().run(h, 60 / t["uiBpm"], 0.0, t["end"] + 0.01, t["leadIn"] - 0.1)
        rows.append((name, fl.score_clock(clock, t, t["leadIn"] + 2 * t["beatsPerBar"] * 60 / t["uiBpm"])))
    return rows


def show(label, rows):
    print(f"{label:28s}", " ".join(f"{n[:6]:>6s} {r['mae']:4.0f}/{r['w60']:.2f}/{r['bias']:+4.0f}" for n, r in rows),
          f"| mae {np.mean([r['mae'] for _, r in rows]):.0f} w60 {np.mean([r['w60'] for _, r in rows]):.2f}")


if __name__ == "__main__":
    if len(sys.argv) > 1: pass
    base = dict(phase_gain=0.7, period_gain=0.2, adaptive=True, sigma=0.2, peak=True, max_step=0.15)
    show("pll chosen", evaluate(lambda: fl.PllFollower(**base)))
    for kw in [{}, dict(fit_beats=8), dict(phase_gain=0.8, period_gain=0.5), dict(tightness=100)]:
        show(f"dp {kw}", evaluate(lambda: fl.DpFollower(**kw)))
