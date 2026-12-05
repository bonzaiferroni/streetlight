import sys, os, numpy as np, mir1k, melody as ml
C = os.path.join(mir1k.DATA, "..", "features")
tag = sys.argv[1]
for r in ("voice", "5", "0", "-5"):
    for v in (0.0, 0.3, 0.5, 0.7):
        sc = []
        for c in mir1k.clips()[::4]:
            y = dict(np.load(os.path.join(C, f"{c}.{r}.{tag}.npz"))); t, ref = mir1k.pitch(c)
            e = np.where(y["along"] >= v * np.median(y["along"]), y["midi"], np.nan)
            idx = np.clip(np.searchsorted(y["times"], t), 0, len(e) - 1)
            sc.append(ml.frame_scores(e[idx], ref))
        print(f"{tag} {r:>6} voicing {v}:", {m: round(np.mean([x[m] for x in sc]), 3) for m in sc[0]})
