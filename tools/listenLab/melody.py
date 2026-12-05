"""Melody on GuitarSet solo takes: the top sounding note as reference, pitch trackers, note segmentation, and the
scores of frames and notes."""

import numpy as np

import baseline as b

HOP = 480
FRAME = 2048
WINDOW = 1024


def reference_frames(notes, times):
    """The top sounding midi pitch at each time, NaN where none sounds."""
    out = np.full(len(times), np.nan)
    for n in notes:
        on = (times >= n["time"]) & (times < n["time"] + n["duration"])
        out[on] = np.fmax(out[on], n["midi"])
    return out


def reference_notes(notes, chord_window=0.03):
    """The melody as notes: of notes starting within chord_window of each other, the top one."""
    out = []
    for n in sorted(notes, key=lambda x: (x["time"], -x["midi"])):
        if out and n["time"] - out[-1]["time"] < chord_window:
            if n["midi"] > out[-1]["midi"]:
                out[-1] = n
            continue
        out.append(n)
    return out


def yin(samples, rate, threshold=0.15, min_hz=60, max_hz=1100):
    """The shipped YIN of MusicAnalyzer: (times of frame centers, hertz or NaN, confidence, rms)."""
    count = (len(samples) - FRAME) // HOP + 1
    min_lag, max_lag = rate // max_hz, min(rate // min_hz, FRAME - WINDOW)
    times = (np.arange(count) * HOP + FRAME / 2) / rate
    hertz = np.full(count, np.nan)
    conf = np.zeros(count)
    rms = np.zeros(count)
    lags = np.arange(max_lag + 1)
    for i in range(count):
        frame = samples[i * HOP: i * HOP + FRAME].astype(np.float64)
        rms[i] = np.sqrt((frame ** 2).mean())
        w = frame[:WINDOW]
        # difference function by FFT correlation
        corr = np.fft.irfft(np.conj(np.fft.rfft(w, 4096)) * np.fft.rfft(frame, 4096), 4096)[: max_lag + 1]
        sq = np.concatenate([[0.0], np.cumsum(frame ** 2)])
        diff = sq[WINDOW] + (sq[lags + WINDOW] - sq[lags]) - 2 * corr
        diff[0] = 0
        running = np.cumsum(diff[1:])
        cmnd = np.ones(max_lag + 1)
        cmnd[1:] = np.where(running > 0, diff[1:] * np.arange(1, max_lag + 1) / np.maximum(running, 1e-12), 1)
        below = np.flatnonzero(cmnd[min_lag:] < threshold)
        if len(below) == 0:
            conf[i] = np.clip(1 - cmnd[min_lag:].min(), 0, 1)
            continue
        lag = min_lag + below[0]
        while lag < max_lag and cmnd[lag + 1] < cmnd[lag]:
            lag += 1
        shift = 0.0
        if 0 < lag < max_lag:
            a, c, d = cmnd[lag - 1], cmnd[lag], cmnd[lag + 1]
            den = a - 2 * c + d
            shift = 0.0 if abs(den) < 1e-12 else 0.5 * (a - d) / den
        hertz[i] = rate / (lag + shift)
        conf[i] = 1 - cmnd[lag]
    return times, hertz, conf, rms


def to_midi(hertz):
    with np.errstate(invalid="ignore", divide="ignore"):
        return 69 + 12 * np.log2(hertz / 440)


def frame_scores(est_midi, ref_midi):
    """voicing recall, voicing false alarm, raw pitch accuracy (of voiced reference frames, est within 50 cents),
    raw chroma accuracy (octave errors forgiven), overall accuracy."""
    rv, ev = ~np.isnan(ref_midi), ~np.isnan(est_midi)
    both = rv & ev
    close = np.zeros(len(ref_midi), bool)
    close[both] = np.abs(est_midi[both] - ref_midi[both]) <= 0.5
    chroma = np.zeros(len(ref_midi), bool)
    d = np.abs(est_midi[both] - ref_midi[both]) % 12
    chroma[both] = np.minimum(d, 12 - d) <= 0.5
    return dict(recall=both.sum() / max(1, rv.sum()), false_alarm=(ev & ~rv).sum() / max(1, (~rv).sum()),
                rpa=close.sum() / max(1, rv.sum()), rca=chroma.sum() / max(1, rv.sum()),
                oa=(close.sum() + (~rv & ~ev).sum()) / len(ref_midi))


def note_f(est, ref, onset_window=0.05, pitch_window=0.5):
    """Note F (onsets within onset_window, pitch within pitch_window semitones), each reference matched once."""
    if not est or not ref:
        return 0.0, 0.0, 0.0
    used = np.zeros(len(est), bool)
    hits = 0
    est_on = np.array([e["time"] for e in est])
    est_p = np.array([e["midi"] for e in est])
    for r in ref:
        ok = (~used) & (np.abs(est_on - r["time"]) <= onset_window) & (np.abs(est_p - r["midi"]) <= pitch_window)
        idx = np.flatnonzero(ok)
        if len(idx):
            used[idx[np.argmin(np.abs(est_on[idx] - r["time"]))]] = True
            hits += 1
    p, rc = hits / len(est), hits / len(ref)
    return (0.0 if hits == 0 else 2 * p * rc / (p + rc)), p, rc


def segment(times, midi, min_duration=0.05, onsets=None, jump=0.6):
    """Notes from a frame pitch track: a note runs while the pitch stays within jump semitones of its median so far,
    and also breaks at each onset time given; notes shorter than min_duration are dropped. Each note's pitch is the
    median of its frames."""
    notes = []
    current = []
    onset_frames = set() if onsets is None else set(np.searchsorted(times, onsets))

    def close_note():
        if current:
            start, end = times[current[0]], times[current[-1]] + (times[1] - times[0])
            if end - start >= min_duration:
                notes.append(dict(time=start, duration=end - start, midi=float(np.median(midi[current]))))

    for i, m in enumerate(midi):
        if np.isnan(m):
            close_note()
            current = []
            continue
        if current and (abs(m - np.median(midi[current])) > jump or i in onset_frames):
            close_note()
            current = []
        current.append(i)
    close_note()
    return notes


def onset_times(flux, hop, center, spread=3, delta=0.5, window=0.3):
    """Peaks of flux above its running median plus delta of its spread, at least spread frames apart."""
    from scipy.ndimage import median_filter
    w = max(3, int(window / hop))
    base = median_filter(flux, size=w)
    level = base + delta * flux.std()
    out = []
    for i in range(1, len(flux) - 1):
        lo, hi = max(0, i - spread), min(len(flux), i + spread + 1)
        if flux[i] == flux[lo:hi].max() and flux[i] > level[i]:
            out.append(i * hop + center)
    return np.array(out)


def onset_scores(est_onsets, ref_notes, window=0.05):
    ref = np.array(sorted({round(n["time"], 3) for n in ref_notes}))
    return note_f([dict(time=t, midi=0) for t in est_onsets], [dict(time=t, midi=0) for t in ref], window, 1)


def onset_notes(times, midi, onsets, skip=0.03, min_voiced=0.5, max_duration=2.0):
    """A note per onset, running to the next onset: its pitch the median of the voiced frames after skip seconds, or
    no note when under min_voiced of those frames are voiced. A long gap is cut at max_duration."""
    notes = []
    bounds = list(onsets) + [times[-1]]
    for start, end in zip(bounds[:-1], bounds[1:]):
        end = min(end, start + max_duration)
        frames = (times >= start + skip) & (times < end)
        if frames.sum() == 0:
            continue
        voiced = midi[frames][~np.isnan(midi[frames])]
        if len(voiced) < min_voiced * frames.sum():
            continue
        notes.append(dict(time=float(start), duration=float(end - start), midi=float(np.median(voiced))))
    return notes


def lift_subharmonics(notes, intervals=(12, 19, 24, 28), tolerance=0.6, reach=3.0):
    """Notes that sit a subharmonic interval below both neighbours, where the neighbours lie within reach semitones of
    the lifted pitch, raised by that interval: YIN's period-multiple misses."""
    out = [dict(n) for n in notes]
    for i in range(1, len(out) - 1):
        before, after = out[i - 1]["midi"], out[i + 1]["midi"]
        for interval in intervals:
            lifted = out[i]["midi"] + interval
            if abs(lifted - before) <= reach + tolerance and abs(lifted - after) <= reach + tolerance \
                    and before - out[i]["midi"] > interval - reach - tolerance:
                out[i]["midi"] = lifted
                break
    return out
