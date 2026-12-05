"""Offline sweeps over cached features: key profiles and temperatures, tempo front ends, priors and temperatures."""

import numpy as np

import baseline as b
import score

PROFILES = {
    "kk": (b.KK_MAJOR, b.KK_MINOR),
    "temperley": (np.array([.748, .060, .488, .082, .670, .460, .096, .715, .104, .366, .057, .400]),
                  np.array([.712, .084, .474, .618, .049, .460, .105, .747, .404, .067, .133, .330])),
    "albrecht": (np.array([.238, .006, .111, .006, .137, .094, .016, .214, .009, .080, .008, .081]),
                 np.array([.220, .006, .104, .123, .019, .103, .012, .214, .062, .022, .061, .052])),
    "shaath": (np.array([6.6, 2.0, 3.5, 2.3, 4.6, 4.0, 2.5, 5.2, 2.4, 3.7, 2.3, 3.4]),
               np.array([6.5, 2.7, 3.5, 5.4, 2.6, 3.5, 2.5, 5.2, 4.0, 2.7, 4.3, 3.2])),
    "diatonic": (np.array([1, 0, 1, 0, 1, 1, 0, 1, 0, 1, 0, 1.]),
                 np.array([1, 0, 1, 1, 0, 1, 0, 1, 1, 0, 1, 1.])),
}


def best_temperature(fit_rows, truths, candidates=np.geomspace(0.005, 0.5, 60)):
    """The softmax temperature minimizing log loss of truth over rows of fits (truth given as an index mask)."""
    losses = []
    for t in candidates:
        loss = 0.0
        for fits, truth in zip(fit_rows, truths):
            p = b.softmax(np.asarray(fits), t)
            loss -= np.log(max(p[truth].sum(), 1e-9))
        losses.append(loss / len(truths))
    i = int(np.argmin(losses))
    return float(candidates[i]), float(losses[i])


def key_sweep(rows, chroma_names, profile_names=tuple(PROFILES), temperature=b.KEY_TEMPERATURE, style=None):
    rows = [r for r in rows if style is None or r[1]["style"] == style]
    print(f"--- key, style={style or 'all'}, n={len(rows)}")
    for c in chroma_names:
        for p in profile_names:
            major, minor = PROFILES[p]
            fits = [b.key_fits(f[c], major, minor) for _, _, f in rows]
            truths = [l["key_index"] for _, l, _ in rows]
            results = [([(int(k), float(pr[k])) for k in np.argsort(-pr)], t)
                       for pr, t in ((b.softmax(fi, temperature), t) for fi, t in zip(fits, truths))]
            rep = score.key_report(results)
            t_best, loss_best = best_temperature(fits, truths)
            print(f"{c:24s} {p:10s} exact={rep['exact']:.3f} mirex={rep['mirex']:.3f} top3={rep['top3']:.3f} "
                  f"loss={rep['log_loss']:.3f} best_T={t_best:.3f}->{loss_best:.3f} "
                  + " ".join(f"{k}={v:.2f}" for k, v in rep["relations"].items() if k != "exact"))
