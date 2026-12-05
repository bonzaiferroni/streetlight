"""Beat tracking by dynamic programming (Ellis 2007) and downbeat phase from beat-synchronous chroma change and
accent."""

import numpy as np

import baseline as b

BEST_TEMPO = dict(bar_weights={1: 1, 2: 1, 4: 1, 8: 1}, octaves=0.75, interior_only=True, bpms=np.arange(40, 241))


def onset_envelope(flux, hop, seconds=0.5):
    w = max(1, int(seconds / hop))
    env = np.maximum(0, flux - np.convolve(flux, np.ones(w) / w, mode="same"))
    return env / (env.std() or 1)


def track(env, hop, bpm, tightness=100.0):
    """Beat times in seconds: the path through onset strength whose steps stay near the period of bpm."""
    period = 60.0 / bpm / hop
    n = len(env)
    score = env.copy()
    back = np.full(n, -1)
    lags = np.arange(int(round(period / 2)), int(round(2 * period)) + 1)
    penalty = -tightness * np.log(lags / period) ** 2
    for t in range(lags[0], n):
        prev = t - lags
        valid = prev >= 0
        if not valid.any():
            continue
        candidates = score[prev[valid]] + penalty[valid]
        i = int(np.argmax(candidates))
        if candidates[i] > 0:
            score[t] = env[t] + candidates[i]
            back[t] = prev[valid][i]
    # end at the best score within the last period
    tail = np.arange(max(0, n - int(period)), n)
    t = int(tail[np.argmax(score[tail])])
    path = [t]
    while back[t] >= 0:
        t = int(back[t])
        path.append(t)
    # a frame is stamped at its center, FRAME_SIZE / 2 after its start
    return np.array(path[::-1]) * hop + b.FRAME_SIZE / 2 * hop / b.HOP_SIZE


def f_measure(estimated, reference, window=0.07):
    if len(estimated) == 0 or len(reference) == 0:
        return 0.0
    used = np.zeros(len(estimated), bool)
    hits = 0
    for r in reference:
        d = np.abs(estimated - r)
        d[used] = np.inf
        i = int(np.argmin(d))
        if d[i] <= window:
            used[i] = True
            hits += 1
    precision, recall = hits / len(estimated), hits / len(reference)
    return 0.0 if hits == 0 else 2 * precision * recall / (precision + recall)


def beat_sync(frames_values, frame_hop, beat_times):
    """The mean of per-frame rows between consecutive beats, one row per beat (the last beat runs to the end)."""
    edges = np.round(np.append(beat_times, beat_times[-1] + np.median(np.diff(beat_times))) / frame_hop).astype(int)
    edges = np.clip(edges, 0, len(frames_values) - 1)
    return np.stack([frames_values[a:max(a + 1, c)].mean(axis=0) for a, c in zip(edges[:-1], edges[1:])])


def downbeat_phase(beat_chroma, beat_accent, meter=4, accent_weight=0.5):
    """(phase, scores per phase): the beat index mod meter where chords change most and accents land."""
    unit = b.unit_rows(beat_chroma)
    change = np.concatenate([[0.0], 1 - (unit[1:] * unit[:-1]).sum(axis=1)])
    accent = (beat_accent - beat_accent.mean()) / (beat_accent.std() or 1)
    change = (change - change.mean()) / (change.std() or 1)
    scores = np.array([(change[p::meter].mean() + accent_weight * accent[p::meter].mean()) for p in range(meter)])
    return int(np.argmax(scores)), scores


def track_anchored(env, hop, bpm, anchor_seconds, tightness=300.0, weight=50.0):
    """Beats as track, with the user's marked beat at anchor_seconds made too strong to skip."""
    env = env.copy()
    at = int(round((anchor_seconds - FRAME_CENTER_SECONDS(hop)) / hop))
    if 0 <= at < len(env):
        env[at] += weight
    return track(env, hop, bpm, tightness)


def FRAME_CENTER_SECONDS(hop):
    return b.FRAME_SIZE / 2 * hop / b.HOP_SIZE


def chord_change(beat_chroma):
    unit = b.unit_rows(beat_chroma)
    return np.concatenate([[0.0], 1 - (unit[1:] * unit[:-1]).sum(axis=1)])


def downbeats(beat_times, frame_chroma, chroma_hop, meter=4):
    """(downbeat times, phase scores): the beats where chord change, read in windows centered on each beat so an
    anticipated change counts on the beat it leads into, is strongest on average."""
    period = np.median(np.diff(beat_times))
    change = chord_change(beat_sync(frame_chroma, chroma_hop, np.maximum(0, beat_times - period / 2)))
    scores = np.array([change[p::meter].mean() for p in range(meter)])
    return beat_times[int(np.argmax(scores))::meter], scores

