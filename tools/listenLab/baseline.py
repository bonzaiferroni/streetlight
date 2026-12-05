"""A faithful port of the Music Studio analysis as it ships: MusicAnalyzer's clipChroma and fluxes, keyGuessesOf and
tempoGuessesOf. Variants live in their own modules and are scored against this."""

import numpy as np

FRAME_SIZE = 2048
FFT_SIZE = FRAME_SIZE * 2
HOP_SIZE = 480
MIN_CHROMA_HERTZ = 150.0
MAX_CHROMA_HERTZ = 4000.0
THINNED_HARMONICS = 5
HARMONIC_SHARE = 0.8

KK_MAJOR = np.array([6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88])
KK_MINOR = np.array([6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17])
KEY_TEMPERATURE = 0.1

MIN_BPM, MAX_BPM, CENTER_BPM = 50, 200, 120.0
PRIOR_OCTAVES = 1.0
BAR_WEIGHTS = {1: 1.0, 2: 0.5, 4: 0.25}
TEMPO_TEMPERATURE = 0.05

PITCH_NAMES = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]


class Frames:
    """The spectra of a mono capture as MusicAnalyzer frames it: rectangular frames of FRAME_SIZE, HOP_SIZE apart,
    zero-padded to FFT_SIZE."""

    def __init__(self, samples, sample_rate):
        self.sample_rate = sample_rate
        self.hop_seconds = HOP_SIZE / sample_rate
        count = (len(samples) - FRAME_SIZE) // HOP_SIZE + 1
        index = np.arange(FRAME_SIZE)[None, :] + HOP_SIZE * np.arange(count)[:, None]
        frames = samples[index].astype(np.float64)
        self.rms = np.sqrt((frames ** 2).mean(axis=1))
        self.spectra = np.abs(np.fft.rfft(frames, n=FFT_SIZE, axis=1))[:, : FFT_SIZE // 2]
        hertz = np.arange(FFT_SIZE // 2) * sample_rate / FFT_SIZE
        with np.errstate(divide="ignore"):
            semitone = 69 + 12 * np.log2(hertz / 440)
        semitone[(hertz < MIN_CHROMA_HERTZ) | (hertz > MAX_CHROMA_HERTZ)] = np.nan
        self.semitone_of_bin = semitone


def chroma_matrix(semitone_of_bin):
    """The (bins, 12) matrix that folds a magnitude spectrum into pitch classes, each bin shared between its two
    semitones by nearness."""
    matrix = np.zeros((len(semitone_of_bin), 12))
    for b, s in enumerate(semitone_of_bin):
        if np.isnan(s):
            continue
        below = np.floor(s)
        share = s - below
        matrix[b, int(below) % 12] += 1 - share
        matrix[b, (int(below) + 1) % 12] += share
    return matrix


def unit_rows(values):
    length = np.sqrt((values ** 2).sum(axis=-1, keepdims=True))
    return np.where(length > 0, values / np.where(length > 0, length, 1), values)


def fundamentals_of(spectra, harmonics=THINNED_HARMONICS, share=HARMONIC_SHARE):
    """Each spectrum with the harmonics of each bin thinned, lowest bin first, as MusicAnalyzer.fundamentalsOf."""
    residual = spectra.copy()
    bins = residual.shape[1]
    for b in range(1, bins // 2 + 1):
        energy = residual[:, b]
        for h in range(2, harmonics + 1):
            at = b * h
            if at >= bins:
                break
            residual[:, at] = np.maximum(0.0, residual[:, at] - energy * share / h)
    return residual


def clip_chroma(frames, harmonics=THINNED_HARMONICS, share=HARMONIC_SHARE):
    matrix = chroma_matrix(frames.semitone_of_bin)
    fundamental = unit_rows(fundamentals_of(frames.spectra, harmonics, share) @ matrix)
    return unit_rows((fundamental * frames.rms[:, None]).sum(axis=0))


def fluxes_of(frames):
    rise = np.maximum(np.diff(frames.spectra, axis=0), 0).sum(axis=1)
    return np.concatenate([[0.0], rise])


def key_fits(chroma, major=KK_MAJOR, minor=KK_MINOR):
    """The Pearson fit of chroma to each of 24 keys, index tonic * 2 + (0 major, 1 minor)."""
    fits = np.zeros(24)
    for tonic in range(12):
        for m, profile in enumerate((major, minor)):
            fits[tonic * 2 + m] = np.corrcoef(chroma, np.roll(profile, tonic))[0, 1] if chroma.std() > 0 else 0.0
    return fits


def softmax(fits, temperature):
    weights = np.exp((fits - fits.max()) / temperature)
    return weights / weights.sum()


def key_guesses(chroma, temperature=KEY_TEMPERATURE, **profiles):
    """(key index, certainty) most certain first."""
    certainty = softmax(key_fits(chroma, **profiles), temperature)
    order = np.argsort(-certainty)
    return [(int(k), float(certainty[k])) for k in order]


def key_name(k):
    return f"{PITCH_NAMES[k // 2]} {'minor' if k % 2 else 'major'}"


def correlation_at(values, lag):
    whole = int(np.floor(lag))
    share = lag - whole
    count = len(values) - whole - 1
    if count <= 0:
        return 0.0
    later = values[whole: whole + count] * (1 - share) + values[whole + 1: whole + 1 + count] * share
    return float((values[:count] * later).sum() / count)


def tempo_fits(fluxes, hop_seconds, bar_weights=BAR_WEIGHTS, center=CENTER_BPM, octaves=PRIOR_OCTAVES,
               bpms=None):
    bpms = np.arange(MIN_BPM, MAX_BPM + 1) if bpms is None else bpms
    strengths = fluxes - fluxes.mean()
    energy = correlation_at(strengths, 0.0)
    fits = []
    for bpm in bpms:
        lag = 60.0 / bpm / hop_seconds
        repetition = sum(correlation_at(strengths, lag * beats) * w for beats, w in bar_weights.items()) / (
            sum(bar_weights.values()) * energy) if energy > 0 else 0.0
        distance = np.log2(bpm / center) / octaves
        fits.append(repetition * np.exp(-0.5 * distance ** 2))
    return bpms, np.array(fits)


def peaks_of(fits, interior_only=False):
    """(index, fit) of each local maximum, refined by a parabola, as tempoGuesses.peaksOf."""
    peaks = []
    n = len(fits)
    for i in range(n):
        before = fits[i - 1] if i > 0 else None
        after = fits[i + 1] if i < n - 1 else None
        at = fits[i]
        if (before is not None and before >= at) or (after is not None and after > at):
            continue
        if before is None or after is None:
            if not interior_only:
                peaks.append((float(i), at))
            continue
        denominator = before - 2 * at + after
        shift = 0.0 if denominator == 0 else 0.5 * (before - after) / denominator
        peaks.append((i + shift, at - 0.25 * (before - after) * shift))
    return peaks


def tempo_guesses(fluxes, hop_seconds, temperature=TEMPO_TEMPERATURE, interior_only=False, **kwargs):
    """(bpm, certainty) most certain first."""
    bpms, fits = tempo_fits(fluxes, hop_seconds, **kwargs)
    peaks = peaks_of(fits, interior_only)
    if not peaks:
        return []
    weights = softmax(np.array([f for _, f in peaks]), temperature)
    guesses = [(float(bpms[0] + i), float(w)) for (i, _), w in zip(peaks, weights)]
    return sorted(guesses, key=lambda g: -g[1])
