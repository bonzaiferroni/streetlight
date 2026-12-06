"""Test performances with their ground truth: a chart, a melody drawn over it, a tempo the performer drifts through,
rendered as a voice, a strummed guitar, or both. The performer comes in after the drummer's lead-in of two bars at the
tempo the UI gives, and does not hear the band (no echo, and no listening back)."""
import json
from dataclasses import dataclass, field

import numpy as np

import tones as tn

MAJOR = [0, 2, 4, 5, 7, 9, 11]
MINOR = [0, 2, 3, 5, 7, 8, 10]
NUMERALS = {"I": (0, "maj"), "ii": (2, "min"), "iii": (4, "min"), "IV": (5, "maj"), "V": (7, "maj"),
            "vi": (9, "min"), "i": (0, "min"), "iv": (5, "min"), "v": (7, "min"), "bVI": (8, "maj"),
            "bVII": (10, "maj"), "III": (3, "maj"), "V7": (7, "maj")}
QUALITY = {"maj": [0, 4, 7], "min": [0, 3, 7]}


@dataclass
class Song:
    name: str
    tonic: int                       # pitch class
    mode: str                        # "maj" or "min"
    beats_per_bar: int
    chart: list                      # numerals, one per bar, or a list of numerals splitting the bar
    ui_bpm: float
    bpm: callable                    # performer bpm by beat index
    parts: tuple = ("voice", "guitar")
    modulate: dict = field(default_factory=dict)   # bar -> semitones the key moves up from there
    strum: str = "pop"
    seed: int = 1
    stop_bar: int = None             # performer stops dead here (the band should end)
    jitter: float = 0.012            # human timing spread, seconds
    melody_density: float = 1.0
    voice_db: float = 4.0            # voice over guitar
    melody_repeat: int = None        # bars after which the melody repeats, moved with the key


def scale_of(tonic, mode):
    return [(tonic + s) % 12 for s in (MAJOR if mode == "maj" else MINOR)]


def chord_of(numeral, tonic):
    degree, quality = NUMERALS[numeral]
    return (tonic + degree) % 12, quality


def beat_times_of(song, beats, start):
    times = [start]
    for k in range(beats):
        times.append(times[-1] + 60.0 / song.bpm(k))
    return np.array(times)


def time_at(beat_times, x):
    k = int(np.floor(x))
    k = min(max(k, 0), len(beat_times) - 2)
    return beat_times[k] + (x - k) * (beat_times[k + 1] - beat_times[k])


def chord_spans(song):
    """(start beat, end beat, root, quality, key tonic) for each chord of the chart."""
    spans = []
    bpb = song.beats_per_bar
    tonic = song.tonic
    for bar, cell in enumerate(song.chart):
        if bar in song.modulate:
            tonic = (song.tonic + song.modulate[bar]) % 12
        cells = cell if isinstance(cell, list) else [cell]
        width = bpb / len(cells)
        for i, numeral in enumerate(cells):
            root, quality = chord_of(numeral, tonic)
            spans.append((bar * bpb + i * width, bar * bpb + (i + 1) * width, root, quality, tonic))
    return spans


def chord_at(spans, beat):
    for span in spans:
        if span[0] <= beat < span[1]:
            return span
    return spans[-1]


RHYTHMS_4 = [[0, 1, 2, 3], [0, 1.5, 2, 3], [0, 0.5, 1, 2, 3], [0, 1, 2, 2.5, 3], [0, 2, 3], [0, 1, 1.5, 2, 3, 3.5],
             [0.5, 1, 2, 3], [0, 1, 2]]
RHYTHMS_3 = [[0, 1, 2], [0, 2], [0, 1.5, 2], [0, 0.5, 1, 2], [0, 1, 2, 2.5]]


def melody_of(song, spans):
    """(start beat, beats, midi) of a melody: chord tones on strong beats, steps between, phrases of four bars that end
    on a long chord tone and a breath."""
    rng = np.random.default_rng(song.seed)
    bpb = song.beats_per_bar
    rhythms = RHYTHMS_4 if bpb == 4 else RHYTHMS_3
    notes = []
    previous = 64 + song.tonic % 12 if song.tonic < 6 else 52 + song.tonic
    previous = 60 + (song.tonic + 4) % 12
    for bar in range(len(song.chart)):
        if song.stop_bar is not None and bar >= song.stop_bar:
            break
        source = bar - (song.melody_repeat or 0)
        here, there = chord_at(spans, bar * bpb), chord_at(spans, source * bpb)
        if song.melody_repeat and bar >= song.melody_repeat and \
                ((here[2] - here[4]) % 12, here[3]) == ((there[2] - there[4]) % 12, there[3]):
            shift = (here[4] - there[4]) % 12
            shift = shift - 12 if shift > 6 else shift
            notes.extend((b + song.melody_repeat * bpb, d, m + shift) for b, d, m in notes
                         if source * bpb <= b < (source + 1) * bpb)
            continue
        phrase_end = bar % 4 == 3
        onsets = [0] if phrase_end else list(rhythms[rng.integers(len(rhythms))])
        if song.melody_density < 1 and not phrase_end and rng.random() > song.melody_density:
            onsets = [0, 2] if bpb == 4 else [0]
        for i, onset in enumerate(onsets):
            beat = bar * bpb + onset
            _, _, root, quality, tonic = chord_at(spans, beat)
            scale = scale_of(tonic, song.mode)
            chord = [(root + s) % 12 for s in QUALITY[quality]]
            strong = onset == 0 or (bpb == 4 and onset == 2)
            candidates = [m for m in range(57, 77) if m % 12 in (chord if strong or phrase_end else scale)]
            steps = np.array([abs(m - previous) for m in candidates], dtype=float)
            pull = np.array([abs(m - 66) for m in candidates]) * 0.08
            weights = np.exp(-(steps - (0 if strong else 1.5)) ** 2 / 6 - pull) + 1e-6
            midi = candidates[rng.choice(len(candidates), p=weights / weights.sum())]
            end = onsets[i + 1] if i + 1 < len(onsets) else (bpb * 0.75 if phrase_end else bpb)
            notes.append((beat, end - onset, int(midi)))
            previous = midi
    return notes


STRUMS = {"pop": {4: [(0, 1, True), (1, 0.6, True), (1.5, 0.5, False), (2.5, 0.6, False), (3, 0.8, True),
                      (3.5, 0.5, False)],
                  3: [(0, 1, True), (1, 0.6, True), (1.5, 0.4, False), (2, 0.6, True), (2.5, 0.4, False)]},
          "quarters": {4: [(b, 1 if b == 0 else 0.7, True) for b in range(4)],
                       3: [(b, 1 if b == 0 else 0.6, True) for b in range(3)]},
          "sparse": {4: [(0, 1, True), (2, 0.7, True)], 3: [(0, 1, True)]}}


def guitar_voicing(root, quality):
    """An open-ish strum voicing: the root low, the triad stacked through an octave and a half."""
    low = 40 + (root - 4) % 12
    tones_ = [low]
    for interval in (7, 12, 12 + QUALITY[quality][1], 19, 24):
        tones_.append(low + interval)
    return [m for m in tones_ if m <= 69]


@dataclass
class Performance:
    song: Song
    samples: np.ndarray
    voice_samples: np.ndarray
    guitar_samples: np.ndarray
    truth: dict


def perform(song):
    rng = np.random.default_rng(song.seed + 100)
    bpb = song.beats_per_bar
    lead_in = 2 * bpb * 60.0 / song.ui_bpm
    total_beats = len(song.chart) * bpb
    beat_times = beat_times_of(song, total_beats + bpb, lead_in + rng.normal(0, 0.01))
    spans = chord_spans(song)
    melody = melody_of(song, spans)
    stop_beat = song.stop_bar * bpb if song.stop_bar is not None else total_beats
    seconds = time_at(beat_times, stop_beat) + 3.0
    n = int(seconds * tn.SR)
    voice = np.zeros(n)
    guitar = np.zeros(n)

    def when(beat):
        return time_at(beat_times, beat) + rng.normal(0, song.jitter)

    if "guitar" in song.parts:
        for bar in range(len(song.chart)):
            if bar * bpb >= stop_beat:
                break
            for offset, velocity, down in STRUMS[song.strum][bpb]:
                beat = bar * bpb + offset
                # the change is pushed onto the "and" of the last beat a third of the time
                lookup = beat + 0.5 if offset == bpb - 0.5 and rng.random() < 0.33 else beat
                _, _, root, quality, _ = chord_at(spans, lookup)
                held = 60 / song.bpm(int(beat)) * (0.5 if offset % 1 else 1) * 1.1
                tn.strum(guitar, when(beat), guitar_voicing(root, quality), max(held, 0.25),
                         velocity * rng.uniform(0.85, 1.05), down)
            if bar * bpb + bpb >= stop_beat:
                _, _, root, quality, _ = chord_at(spans, stop_beat - 1)
                tn.strum(guitar, when(stop_beat), guitar_voicing(root, quality), 2.5, 1.0, True)
    if "voice" in song.parts:
        for i, (beat, beats, midi) in enumerate(melody):
            start = when(beat)
            end = time_at(beat_times, beat + beats) - 0.06
            tn.add(voice, start, tn.voice(midi, max(0.12, end - start), rng.uniform(0.8, 1.0), seed=i))
    if "guitar" in song.parts and "voice" in song.parts:
        level = np.sqrt(np.mean(guitar ** 2)) / max(np.sqrt(np.mean(voice ** 2)), 1e-9) * 10 ** (song.voice_db / 20)
        voice *= level
    mix = tn.room(voice + guitar)
    mix *= 0.5 / np.max(np.abs(mix))
    scale = 0.5 / np.max(np.abs(voice + guitar))
    truth = {
        "name": song.name, "beatsPerBar": bpb, "uiBpm": song.ui_bpm, "leadIn": lead_in, "parts": list(song.parts),
        "beats": [float(t) for t in beat_times[:stop_beat + 1]],
        "chords": [{"start": time_at(beat_times, s), "end": time_at(beat_times, e), "root": r, "quality": q,
                    "key": k, "mode": song.mode, "startBeat": s}
                   for s, e, r, q, k in spans if s < stop_beat],
        "melody": [{"start": time_at(beat_times, b), "end": time_at(beat_times, b + d), "midi": m}
                   for b, d, m in melody] if "voice" in song.parts else [],
        "end": float(time_at(beat_times, stop_beat)),
    }
    return Performance(song, mix.astype(np.float32), voice * scale, guitar * scale, truth)


def steady(bpm):
    return lambda k: bpm


def ramp(start, end, beats):
    return lambda k: start + (end - start) * min(k, beats) / beats


def rubato(base, depth, period, slow_from=None):
    """A tempo that breathes around [base] with a ritardando from beat [slow_from]."""
    def bpm(k):
        value = base * (1 + depth * np.sin(2 * np.pi * k / period))
        if slow_from is not None and k > slow_from:
            value *= max(0.6, 1 - 0.03 * (k - slow_from))
        return value
    return bpm


VERSE = ["I", "V", "vi", "IV"] * 2
SONGS = {
    "strum": Song("strum", 7, "maj", 4, VERSE * 2, 96, steady(96), parts=("guitar",)),
    "sing": Song("sing", 2, "maj", 4, ["I", "IV", "V", "I", "vi", "IV", "V", "I"] * 2, 84, steady(80),
                 parts=("voice",), seed=4, melody_repeat=8),
    "together": Song("together", 9, "min", 4, ["i", "bVI", "bVII", "i"] * 3 + ["iv", "i", "bVII", "i"], 100,
                     ramp(100, 106, 48), seed=6, melody_repeat=4),
    "drift": Song("drift", 0, "maj", 4, ["I", "vi", "IV", "V"] * 4, 92, ramp(88, 102, 56), seed=8, melody_repeat=8),
    "waltz": Song("waltz", 2, "maj", 3, ["I", "IV", "I", "V", "I", "IV", ["V", "V"], "I"] * 2, 120,
                  steady(120), seed=9),
    "lift": Song("lift", 7, "maj", 4, VERSE + VERSE, 104, steady(104), modulate={8: 2}, seed=11, melody_repeat=8),
    "breathe": Song("breathe", 4, "maj", 4, ["I", "iii", "IV", "V"] * 3 + ["I", "IV", "V", "I"], 76,
                    rubato(76, 0.05, 16, slow_from=56), strum="sparse", seed=12),
    "stop": Song("stop", 5, "maj", 4, VERSE * 2, 110, steady(110), stop_bar=11, seed=13),
}


def chord_name(root, quality):
    names = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]
    return names[root] + ("m" if quality == "min" else "")


if __name__ == "__main__":
    import sys
    import soundfile as sf
    out = sys.argv[1] if len(sys.argv) > 1 else "../../data/band/songs"
    import os
    os.makedirs(out, exist_ok=True)
    for name, song in SONGS.items():
        p = perform(song)
        sf.write(f"{out}/{name}.wav", p.samples, tn.SR)
        json.dump(p.truth, open(f"{out}/{name}.json", "w"), indent=1)
        print(name, f"{len(p.samples) / tn.SR:.1f}s", " ".join(chord_name(c["root"], c["quality"])
                                                               for c in p.truth["chords"][:8]))
