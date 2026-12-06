"""The chart as the band hears it, beat by beat on its own clock: the key, the chord heard on each beat once it has
passed, and the chord the band commits to for the next beat before it is heard."""
from dataclasses import dataclass, field

import numpy as np

import ear

ALBRECHT_MAJOR = np.array([.238, .006, .111, .006, .137, .094, .016, .214, .009, .080, .008, .081])
ALBRECHT_MINOR = np.array([.220, .006, .104, .123, .019, .103, .012, .214, .062, .022, .061, .052])
QUALITIES = {"maj": [0, 4, 7], "min": [0, 3, 7]}
CHORDS = [(root, quality) for root in range(12) for quality in ("maj", "min")]
TEMPLATES = np.array([[1.0 if (pc - root) % 12 in QUALITIES[q] else 0.0 for pc in range(12)] for root, q in CHORDS])
TEMPLATES[:, :] = TEMPLATES / np.linalg.norm(TEMPLATES, axis=1, keepdims=True)
DIATONIC = {"maj": [(0, "maj"), (2, "min"), (4, "min"), (5, "maj"), (7, "maj"), (9, "min")],
            "min": [(0, "min"), (3, "maj"), (5, "min"), (7, "min"), (7, "maj"), (8, "maj"), (10, "maj")]}
KEYS = [(tonic, mode) for tonic in range(12) for mode in ("maj", "min")]


def unit(v):
    n = np.linalg.norm(v)
    return v / n if n > 0 else v


def key_fits(chroma):
    out = []
    for tonic, mode in KEYS:
        profile = np.roll(ALBRECHT_MAJOR if mode == "maj" else ALBRECHT_MINOR, tonic)
        out.append(np.corrcoef(chroma, profile)[0, 1] if chroma.std() > 0 else 0.0)
    return np.array(out)


def beat_chroma(heard, start, end, available):
    """Chroma and bass chroma of the long frames centered in [start, end) and ready by [available]."""
    centers = heard.ready - 2048 / ear.SR
    sel = (centers >= start) & (centers < end) & (heard.ready <= available)
    if not sel.any():
        return None, None, 0.0
    weight = heard.rms[sel][:, None]
    return (heard.chroma[sel] * weight).sum(axis=0), (heard.bass[sel] * weight).sum(axis=0), float(sel.mean())


def melody_chroma(heard, start, end, available):
    """Pitch classes of the sung line in [start, end), each weighted by how long it is held."""
    centers = heard.ready - 1024 / ear.SR
    sel = (centers >= start) & (centers < end) & (heard.ready <= available) & ~np.isnan(heard.pitch)
    out = np.zeros(12)
    np.add.at(out, np.round(heard.pitch[sel]).astype(int) % 12, heard.salience[sel])
    return out


@dataclass
class ChartFollower:
    """Hears a chord per beat and predicts the next.

    [predict]: "hold" repeats the last heard chord; "loop" repeats what came [loop] bars ago once the chart is seen
    to repeat, else holds. [key_memory] is the key's forgetting time in beats."""
    predict: str = "loop"
    key_prior: float = 0.08
    bass_weight: float = 0.25
    key_memory: float = 24.0
    stay: float = 0.08          # favor for keeping the chord off the bar line
    melody_weight: float = 0.0
    span: str = "beat"          # "bar" hears each beat's chord from all of its bar so far
    name: str = "chart"

    def run(self, heard, clock_beats, beats_per_bar, downbeat_index, listen_from, enter_beat):
        """For each band beat: (heard chord index or None, committed chord index or None, key index)."""
        key_chroma = np.zeros(12)
        heard_chords, committed, keys, certainties = [], [], [], []
        key = None
        decay = np.exp(-1 / self.key_memory)
        for k in range(len(clock_beats) - 1):
            start, end = clock_beats[k], clock_beats[k + 1]
            commit_time = end - 0.04
            # commit beat k+1 now: beat k is heard only as far as it has come
            if start < listen_from:
                heard_chords.append(None)
                committed.append(None)
                keys.append(None)
                certainties.append(0)
                continue
            position = (k - downbeat_index) % beats_per_bar
            from_time = clock_beats[k - position] if self.span == "bar" and k - position >= 0 else start
            chroma, bass, share = beat_chroma(heard, from_time, end, commit_time)
            if chroma is None or chroma.sum() <= 0:
                heard_chords.append(heard_chords[-1] if heard_chords else None)
            else:
                key_chroma = key_chroma * decay + unit(chroma)
                fits = key_fits(key_chroma)
                best = int(np.argmax(fits))
                if key is None or fits[best] > fits[key] + 0.08:
                    key = best
                scores = TEMPLATES @ unit(chroma) + self.bass_weight * (TEMPLATES @ bass) / np.linalg.norm(chroma)
                if self.melody_weight:
                    scores += self.melody_weight * (TEMPLATES @ unit(melody_chroma(heard, from_time, end, commit_time)))
                tonic, mode = KEYS[key]
                for degree, quality in DIATONIC[mode]:
                    scores[CHORDS.index(((tonic + degree) % 12, quality))] += self.key_prior
                previous = heard_chords[-1] if heard_chords else None
                if previous is not None and position != 0:
                    scores[previous] += self.stay
                heard_chords.append(int(np.argmax(scores)))
            keys.append(key)
            committed.append(self.next_chord(heard_chords, k + 1, beats_per_bar, downbeat_index))
        return heard_chords, committed, keys

    def next_chord(self, heard_chords, k, beats_per_bar, downbeat_index):
        last = heard_chords[-1]
        if self.predict == "hold" or last is None:
            return last
        loop = self.loop_length(heard_chords, beats_per_bar, downbeat_index)
        if loop is None:
            return last
        source = heard_chords[k - loop]
        return source if source is not None else last

    def loop_length(self, chords, beats_per_bar, downbeat_index):
        """The shortest loop of 1, 2, 4 or 8 bars that the last two bars of heard chords repeat."""
        n = len(chords)
        for bars in (1, 2, 4, 8):
            lag = bars * beats_per_bar
            span = min(2 * beats_per_bar, n - lag)
            if span < beats_per_bar:
                continue
            pairs = [(chords[i], chords[i - lag]) for i in range(n - span, n)]
            if all(a is not None and a == b for a, b in pairs):
                if bars == 1 and len(set(chords[-2 * beats_per_bar:])) == 1:
                    return None    # a held chord says nothing of the loop
                return lag
        return None
