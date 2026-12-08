"""Tempo and meter together, V1: the joint comb of `jointmeter.py` against variants that ask the beat itself to pulse,
scored on GuitarSet's spliced 3/4 and 4/4 comp clips (`meter.py`'s cache) and on the reference sets, whose tempo is
read by Beat This on the official audio (Bruises: 187.5 bpm, 4/4, where the joint comb reads 139 in 3).

    python tempometer.py
"""

import glob
import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np
import soundfile as sf

import baseline as b
import features
import jointmeter as jm

SCRATCH = os.environ.get("LISTEN_WAV", os.path.join(os.path.dirname(__file__), "../../data/listen/wav"))

# truth for the reference sets: Beat This on the official audio, confirmed by the navigator's charts' meter
REFS = {"Bruises": (187.5, 4), "Pardon Me": (107.1, 4), "The Shins - New Slang": (130.4, 4)}


def flux_of(samples, rate):
    h = features.Spectra(samples, rate, 2048, 480, 4096, "hann")
    lm = np.log1p(100 * h.mag)
    return np.concatenate([[0.0], np.maximum(np.diff(lm, axis=0), 0).sum(axis=1)]), h.hop_seconds


def fits(flux, hop, meter, gate=None, octaves=0.75, center=120.0):
    """The joint comb's fit of each bpm in [jm.BPMS] for [meter]. [gate] names how the beat lag's own correlation
    bears on the fit: None (as shipped), "positive" (a beat that does not repeat scores nothing), "min" (the fit is
    at most the beat's own correlation), "half" (the beat's lag counts as much as the rest together)."""
    s = flux - flux.mean()
    energy = b.correlation_at(s, 0.0)
    comb = jm.COMBS[meter]
    out = []
    for bpm in jm.BPMS:
        lag = 60.0 / bpm / hop
        acf = {k: b.correlation_at(s, lag * k) / energy for k in comb}
        rep = sum(acf.values()) / len(acf)
        if gate == "positive":
            rep = rep if acf[1] > 0 else min(rep, 0.0)
        elif gate == "min":
            rep = min(rep, acf[1])
        elif gate == "half":
            rest = [v for k, v in acf.items() if k != 1]
            rep = 0.5 * acf[1] + 0.5 * sum(rest) / len(rest)
        elif gate == "geo":
            rep = np.sqrt(max(acf[1], 0) * max(rep, 0))
        distance = np.log2(bpm / center) / octaves
        out.append(rep * np.exp(-0.5 * distance ** 2))
    return np.array(out)


def best(flux, hop, gate=None):
    """The winning (bpm, meter)."""
    cands = []
    for meter in (4, 3):
        f = fits(flux, hop, meter, gate)
        for i, fit in b.peaks_of(f, interior_only=True):
            cands.append((fit, float(jm.BPMS[0] + i), meter))
    _, bpm, meter = max(cands)
    return bpm, meter


GATES = (None, "positive", "min", "half", "geo")


def spliced(path):
    m = np.load(path)
    out = []
    for meter in (4, 3):
        flux, hop = m[f"m{meter}_flux"], float(m[f"m{meter}_hop"])
        truth = 60 / np.median(np.diff(m[f"m{meter}_beats"]))
        out.append((meter, truth, [best(flux, hop, g) for g in GATES]))
    return out


def reference(name):
    x, r = sf.read(os.path.join(SCRATCH, name + ".wav"))
    flux, hop = flux_of(x, r)
    return name, [best(flux, hop, g) for g in GATES]


def main():
    paths = sorted(glob.glob(os.path.join(features.FEATURES, "*.meter.npz")))
    with ProcessPoolExecutor(16) as pool:
        res = list(pool.map(spliced, paths))
        refs = list(pool.map(reference, [f"{n}.{kind}" for n in REFS for kind in ("official", "capture")]))
    for gi, gate in enumerate(GATES):
        line = []
        for meter in (4, 3):
            rows = [(t, g[gi]) for r in res for (m, t, g) in r if m == meter]
            tempo = np.mean([abs(bpm / t - 1) < 0.04 for t, (bpm, _) in rows])
            right = np.mean([mm == meter for _, (_, mm) in rows])
            both = np.mean([abs(bpm / t - 1) < 0.04 and mm == meter for t, (bpm, mm) in rows])
            line.append(f"{meter}/4 tempo {tempo:.2f} meter {right:.2f} both {both:.2f}")
        refline = " ".join(f"{n.split(' - ')[-1].split('.')[0][:8]}.{n.split('.')[-1][:3]} {g[gi][0]:.0f}/{g[gi][1]}"
                           for n, g in refs)
        print(f"{str(gate):9} " + " | ".join(line) + f" | {refline}", flush=True)


if __name__ == "__main__":
    main()
