"""Tempo sweeps over cached onset curves."""
import numpy as np
import baseline as b
import features
import score


def local_mean_removed(flux, hop, seconds=0.5):
    """Flux minus its running mean, floored at 0: rises above the local level only."""
    w = max(1, int(seconds / hop))
    mean = np.convolve(flux, np.ones(w) / w, mode="same")
    return np.maximum(0, flux - mean)


def evaluate(rows, flux_fn, label, **kwargs):
    results = []
    for _, l, f in rows:
        flux = flux_fn(f)
        results.append((b.tempo_guesses(flux, f["hop"], **kwargs), l["tempo"]))
    r = score.tempo_report(results)
    print(f"{label:46s} acc1={r['acc1']:.3f} acc2={r['acc2']:.3f} top3={r['top3']:.3f} "
          f"cert_truth={r['truth_certainty']:.3f} loss={r['log_loss']:.2f} top_cert={r['top_certainty']:.2f}",
          {k: round(v, 2) for k, v in r["relations"].items() if k != "exact"})
    return results
