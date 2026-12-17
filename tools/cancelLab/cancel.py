"""Ways to take a known backing out of a capture. Each works on mono samples at one rate, the reference already aligned
to the capture within a few milliseconds, and gives the bleed it predicts."""

import numpy as np
from scipy.ndimage import uniform_filter1d
from scipy.signal import fftconvolve, istft, stft

from room import sinc_read


def predict(reference, response):
    return fftconvolve(reference, response)[: len(reference)]


def _emphasize(samples):
    """A first difference, which evens out music's falling spectrum so the fit hears the highs too."""
    return np.concatenate([samples[:1], samples[1:] - 0.95 * samples[:-1]])


def fit(mic, reference, prior, rate, until=None, trust=1.0, rounds=3, steps=40, weighted=True):
    """The response that best explains mic as reference, held toward prior.

    until limits the fit to the capture's first seconds. trust is the share of the prior's own energy the answer may
    stray by. Where the mic holds more than the backing, as while the performer sounds, the residual is loud; weighted
    counts each moment by the inverse of that residual, so the lead-in and the gaps between phrases lead the fit.
    """
    count = len(mic) if until is None else min(len(mic), int(until * rate))
    y, x = _emphasize(mic[:count]), _emphasize(reference[:count])
    taps = len(prior)
    size = 1 << int(np.ceil(np.log2(count + taps)))
    X = np.fft.rfft(x, size)

    def forward(h):
        return np.fft.irfft(np.fft.rfft(h, size) * X, size)[:count]

    def backward(r):
        return np.fft.irfft(np.fft.rfft(r, size) * np.conj(X), size)[:taps]

    # how far each tap may stray: the prior's own smoothed energy there
    spread = trust * uniform_filter1d(prior ** 2, int(0.01 * rate)) + 1e-9 * (prior ** 2).max()
    root = np.sqrt(spread)
    h = prior.copy()
    for _ in range(rounds):
        residual = y - forward(h)
        power = uniform_filter1d(residual ** 2, int(0.05 * rate)) if weighted else np.full(count, np.mean(residual ** 2))
        weight = 1 / (power + 1e-3 * np.mean(y ** 2) * 1e-2)
        # conjugate gradients on the change from the prior, scaled by what each tap may stray
        target = root * backward(weight * (y - forward(prior)))
        z = (h - prior) / root
        apply = lambda v: root * backward(weight * forward(root * v)) + v
        r = target - apply(z)
        p, rr = r.copy(), r @ r
        for _ in range(steps):
            ap = apply(p)
            a = rr / (p @ ap)
            z += a * p
            r -= a * ap
            new = r @ r
            if new < 1e-8 * (target @ target):
                break
            p, rr = r + new / rr * p, new
        h = prior + root * z
    return h


def drift_of(mic, predicted, rate, block_seconds=2.0, reach_seconds=0.004):
    """How far the mic's clock runs from the speaker's in ppm, from where the predicted bleed best lines up with the mic
    in each block."""
    y, x = _emphasize(mic), _emphasize(predicted)
    block, reach = int(block_seconds * rate), int(reach_seconds * rate)
    size = 1 << int(np.ceil(np.log2(2 * block)))
    at, delay, weight = [], [], []
    for start in range(0, len(mic) - block, block // 2):
        a, b = y[start: start + block], x[start: start + block]
        both = np.sqrt((a @ a) * (b @ b))
        if both <= 0:
            continue
        corr = np.fft.irfft(np.fft.rfft(a, size) * np.conj(np.fft.rfft(b, size)), size) / both
        near = np.concatenate([corr[-reach:], corr[: reach + 1]])
        peak = int(np.argmax(near))
        if peak in (0, 2 * reach):
            continue
        low, mid, high = near[peak - 1: peak + 2]
        at.append(start + block / 2)
        delay.append(peak - reach + 0.5 * (low - high) / (low - 2 * mid + high))
        weight.append(max(mid, 0) ** 2)
    at, delay, weight = map(np.array, (at, delay, weight))
    if len(at) < 3:
        return 0.0
    # the median slope between blocks, which blocks that line up with the performer cannot sway
    i, j = np.triu_indices(len(at), 3)
    slopes, trust = (delay[j] - delay[i]) / (at[j] - at[i]), weight[i] * weight[j] * (at[j] - at[i])
    order = np.argsort(slopes)
    middle = np.searchsorted(np.cumsum(trust[order]), trust.sum() / 2)
    return -slopes[order][middle] * 1e6


def fit_drifting(mic, reference, prior, rate, lead_seconds, passes=4, **options):
    """fit, with the reference first resampled to the mic's clock: (response, reference, ppm). The drift shows against a
    response fitted to the lead-in alone, which is too short for the drift to blur."""
    total, warped = 0.0, reference
    for _ in range(passes):
        lead = fit(mic, warped, prior, rate, until=lead_seconds)
        ppm = drift_of(mic, predict(warped, lead), rate)
        if abs(ppm) < 0.3:
            break
        total += ppm
        warped = sinc_read(reference, np.arange(len(reference)) * (1 + total * 1e-6))
    return fit(mic, warped, prior, rate, **options), warped, total


def wobble_of(mic, predicted, rate, block_seconds=0.7, reach=24, stiffness=4.0):
    """The delay left at each frame between the predicted bleed and the mic, in frames: read in overlapping blocks, then
    joined by the smoothest path the sure blocks agree on."""
    y, x = _emphasize(mic), _emphasize(predicted)
    block = int(block_seconds * rate)
    hop = block // 4
    size = 1 << int(np.ceil(np.log2(2 * block)))
    window = np.hanning(block)
    starts = np.arange(0, len(mic) - block, hop)
    delay, sure = np.zeros(len(starts)), np.zeros(len(starts))
    for index, start in enumerate(starts):
        a, b = y[start: start + block] * window, x[start: start + block] * window
        both = np.sqrt((a @ a) * (b @ b))
        if both <= 1e-12:
            continue
        corr = np.fft.irfft(np.fft.rfft(a, size) * np.conj(np.fft.rfft(b, size)), size) / both
        near = np.concatenate([corr[-reach:], corr[: reach + 1]])
        peak = int(np.argmax(near))
        if peak in (0, 2 * reach):
            continue
        low, mid, high = near[peak - 1: peak + 2]
        delay[index] = peak - reach + 0.5 * (low - high) / (low - 2 * mid + high)
        sure[index] = max(mid, 0) ** 2
    count = len(starts)
    if count < 3:
        return np.zeros(len(mic))
    # least squares with a cost on each step, letting go of blocks that miss the path
    steps = np.diff(np.eye(count), axis=0)
    smooth = stiffness * np.mean(sure) * steps.T @ steps + 1e-9 * np.eye(count)
    weight, path = sure.copy(), np.zeros(count)
    for _ in range(8):
        path = np.linalg.solve(np.diag(weight) + smooth, weight * delay)
        weight = sure / (1 + (delay - path) ** 2)
    return np.interp(np.arange(len(mic)), starts + block / 2, path)


def track(mic, reference, response, rate, rounds=3):
    """The reference moved to follow the wobble of the delay to the mic, as response predicts it."""
    total, warped = np.zeros(len(mic)), reference
    frames = np.arange(len(reference))
    for _ in range(rounds):
        total += wobble_of(mic, predict(warped, response), rate)
        warped = sinc_read(reference, np.clip(frames - total, 0, len(reference) - 1))
    return warped


def fit_tracking(mic, reference, prior, rate, lead_seconds, rounds=2, **options):
    """fit, following the wobble of the delay: (response, the reference moved to follow it)."""
    h = fit(mic, reference, prior, rate, until=lead_seconds, **options)
    warped = reference
    for index in range(rounds):
        warped = track(mic, reference, h, rate)
        h = fit(mic, warped, prior, rate, until=lead_seconds if index < rounds - 1 else None, **options)
    return h, warped


def adaptive(mic, reference, prior, step, block=512):
    """The bleed an always-adapting filter predicts: a partitioned frequency-domain NLMS, begun at prior."""
    parts = int(np.ceil(len(prior) / block))
    padded = np.pad(prior, (0, parts * block - len(prior)))
    W = np.fft.rfft(padded.reshape(parts, block), 2 * block, axis=1)
    X = np.zeros((parts, block + 1), complex)
    power = np.full(block + 1, 1e-6)
    out = np.zeros(len(mic))
    past = np.zeros(block)
    for start in range(0, len(mic) - block + 1, block):
        now = reference[start: start + block]
        X = np.roll(X, 1, axis=0)
        X[0] = np.fft.rfft(np.concatenate([past, now]))
        past = now
        guess = np.fft.irfft((W * X).sum(0))[block:]
        out[start: start + block] = guess
        miss = np.fft.rfft(np.concatenate([np.zeros(block), mic[start: start + block] - guess]))
        power = 0.9 * power + 0.1 * (np.abs(X) ** 2).sum(0)
        change = np.fft.irfft(np.conj(X) * miss / (power + 1e-3), axis=1)
        change[:, block:] = 0
        W += step * np.fft.rfft(change, axis=1)
    return out


def mask(cleaned, predicted, rate, lead_seconds, over, floor_db):
    """cleaned, with each moment and frequency turned down by the bleed likely left in it: the predicted bleed, times
    the share of it the lead-in shows was left. over counts that bleed more than once, and floor_db is the most a
    frequency is turned down."""
    size, hop = int(0.064 * rate), int(0.016 * rate)
    _, times, E = stft(cleaned, rate, nperseg=size, noverlap=size - hop)
    _, _, B = stft(predicted, rate, nperseg=size, noverlap=size - hop)
    e, b = np.abs(E) ** 2, np.abs(B) ** 2
    b = uniform_filter1d(b, 3, axis=1)
    lead = (times > 0.2) & (times < lead_seconds - 0.1)
    share = uniform_filter1d(e[:, lead].sum(1), 9) / (uniform_filter1d(b[:, lead].sum(1), 9) + 1e-12)
    left = np.minimum(share, 1)[:, None] * b
    heard = uniform_filter1d(uniform_filter1d(e, 3, axis=1), 3, axis=0)
    gain = np.maximum(1 - over * left / (heard + 1e-12), 10 ** (floor_db / 20))
    _, out = istft(E * gain, rate, nperseg=size, noverlap=size - hop)
    return np.pad(out, (0, max(0, len(cleaned) - len(out))))[: len(cleaned)]
