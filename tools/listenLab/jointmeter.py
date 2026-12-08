"""Tempo and meter together: the onset curve's repetition scored with a duple comb (1, 2, 4, 8 beats) and a triple
comb (1, 3, 6, 12 beats); each candidate is a (bpm, meter) peak, so the winning comb names the meter."""
import numpy as np
import baseline as b

COMBS = {4: {1: 1, 2: 1, 4: 1, 8: 1}, 3: {1: 1, 3: 1, 6: 1, 12: 1}}
BPMS = np.arange(40, 241)


def guesses(flux, hop, temperature=0.024, octaves=0.75, meter_prior=None):
    """((bpm, meter), certainty) most certain first. meter_prior: {meter: weight} added as log prior."""
    meter_prior = meter_prior or {4: 0.0, 3: 0.0}
    candidates = []
    strengths = flux - flux.mean()
    energy = b.correlation_at(strengths, 0.0) or 1.0
    for meter, comb in COMBS.items():
        _, fits = b.tempo_fits(flux, hop, bar_weights=comb, octaves=octaves, bpms=BPMS)
        for i, fit in b.peaks_of(fits, interior_only=True):
            bpm = float(BPMS[0] + i)
            # V1: a beat that does not itself repeat is no beat, however well its bars do (Bruises: 139 in 3 for 185)
            if b.correlation_at(strengths, 60.0 / bpm / hop) / energy <= 0:
                fit = min(fit, 0.0)
            candidates.append(((bpm, meter), fit + temperature * meter_prior[meter]))
    weights = b.softmax(np.array([f for _, f in candidates]), temperature)
    return sorted(((c, float(w)) for (c, _), w in zip(candidates, weights)), key=lambda g: -g[1])


def meter_certainty(gs, meter):
    return sum(w for (_, m), w in gs if m == meter)
