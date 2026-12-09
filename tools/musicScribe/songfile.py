"""The song files of MusicScribe: the input it reads and the song markdown it writes (docs/songs, MusicParser).

The input is a partial song file. Every line is optional, and a line given overrides what MusicScribe finds:

    # Title
    Artist
    Key: D Major         written key, as played with the capo
    Time: 4/4
    Tempo: 108
    Capo: 1
    Downbeat: 0.51       seconds of the recording where bar 1 begins
    Arrangement:
        Intro: 8
        Verse 1: 16
        Chorus: 16
        Chorus
    ## Guitar (Chords)
    -instruments: clean_electric_guitar, distorted_electric_guitar
    ## Vocals (Melody)

A track takes the instruments its -instruments line names, or those its name suggests.
"""
import re
from dataclasses import dataclass, field

import harmony

SLOTS = 4  # slots per beat: sixteenths
TYPES = ("Chords", "Melody", "Lyrics", "Drums")
FAMILIES = {
    "voice": ["voice"],
    "vocal": ["voice"],
    "sing": ["voice"],
    "guitar": ["acoustic_guitar", "clean_electric_guitar", "distorted_electric_guitar"],
    "bass": ["acoustic_bass", "electric_bass", "contrabass"],
    "piano": ["acoustic_piano", "electric_piano"],
    "keys": ["acoustic_piano", "electric_piano", "organ", "synth_pad"],
    "organ": ["organ"],
    "synth": ["synth_lead", "synth_pad"],
    "lead": ["synth_lead"],
    "pad": ["synth_pad"],
    "string": ["violin", "viola", "cello", "string_ensemble", "synth_strings"],
    "drum": ["drums"],
}


@dataclass
class Track:
    name: str
    type: str
    instruments: list = field(default_factory=list)


@dataclass
class Section:
    name: str
    bars: int


@dataclass
class SongInput:
    title: str = ""
    artist: str = ""
    key: tuple = None  # (written tonic pitch class, mode)
    time: int = None  # beats per bar, over a quarter
    tempo: float = None
    capo: int = 0
    downbeat: float = None
    arrangement: list = field(default_factory=list)  # section names in play order
    sections: dict = field(default_factory=dict)  # name -> Section
    tracks: list = field(default_factory=list)
    given: list = field(default_factory=list)  # the fields the input set


LETTERS = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def read_input(text, title):
    song = SongInput(title=title)
    lines = text.splitlines()
    in_arrangement = False
    track = None
    for i, raw in enumerate(lines):
        line = raw.strip()
        if not line:
            continue
        if in_arrangement and raw[0].isspace():
            name, _, bars = line.partition(":")
            name = name.strip()
            if bars.strip():
                song.sections[name] = Section(name, int(bars))
            elif name not in song.sections:
                raise ValueError(f"line {i + 1}: {name} needs its bars where it first plays")
            song.arrangement.append(name)
            continue
        in_arrangement = False
        if line.startswith("## "):
            m = re.match(r"##\s+(.+?)\s*\((\w+)\)\s*$", line)
            if not m or m.group(2).capitalize() not in TYPES:
                raise ValueError(f"line {i + 1}: a track heading names its type, as ## Guitar (Chords)")
            track = Track(m.group(1), m.group(2).capitalize())
            song.tracks.append(track)
            continue
        if line.startswith("# "):
            song.title = line[2:].strip()
            song.given.append("title")
            nxt = lines[i + 1].strip() if i + 1 < len(lines) else ""
            if nxt and ":" not in nxt and not nxt.startswith("#"):
                song.artist = nxt
            continue
        if line == song.artist:
            continue
        label, _, value = line.partition(":")
        label, value = label.strip().lower(), value.strip()
        if label == "-instruments" and track:
            track.instruments = [v.strip() for v in value.split(",") if v.strip()]
        elif label == "key":
            tonic, mode = value.split()
            pc = LETTERS[tonic[0].upper()] + (1 if tonic[1:] == "#" else -1 if tonic[1:] == "b" else 0)
            song.key = (pc % 12, mode.capitalize())
        elif label == "time":
            song.time = int(value.split("/")[0])
        elif label == "tempo":
            song.tempo = float(value)
        elif label == "capo":
            song.capo = int(value) if value else 0
        elif label == "downbeat":
            song.downbeat = float(value)
        elif label == "arrangement":
            in_arrangement = True
        else:
            raise ValueError(f"line {i + 1}: unknown line {line}")
        if label != "-instruments":
            song.given.append(label)
    return song


def instruments_of(track, present):
    """The instruments [track] takes from those [present] in the transcription."""
    if track.instruments:
        return [i for i in track.instruments if i in present]
    name = track.name.lower()
    for word, family in FAMILIES.items():
        if word in name:
            return [i for i in family if i in present]
    return []


def default_tracks(counts):
    """Tracks for the instruments of [counts] (instrument -> notes) when the input names none."""
    tracks = []
    present = {i for i, n in counts.items() if n >= 16}
    plan = [
        ("Vocals", "Melody", FAMILIES["voice"]),
        ("Guitar", "Chords", FAMILIES["guitar"]),
        ("Keys", "Chords", FAMILIES["keys"]),
        ("Lead", "Melody", ["synth_lead"]),
        ("Bass", "Melody", FAMILIES["bass"]),
        ("Drums", "Drums", ["drums"]),
    ]
    taken = set()
    for name, kind, family in plan:
        found = [i for i in family if i in present and i not in taken]
        if found:
            tracks.append(Track(name, kind, found))
            taken.update(found)
    for i in sorted(present - taken):
        tracks.append(Track(i.replace("_", " ").title(), "Melody", [i]))
    return tracks


# --- writing -------------------------------------------------------------------------------------------------------

def degree(pitch, major_tonic):
    """Jianpu for a MIDI [pitch], counted from [major_tonic] over middle C."""
    semis = pitch - 60 - major_tonic
    octave, step = divmod(semis, 12)
    text = ["1", "#1", "2", "#2", "3", "4", "#4", "5", "#5", "6", "#6", "7"][step]
    return text + ("'" * octave if octave > 0 else "," * -octave)


FRACTIONS = {1: "\\\\", 2: "\\", 3: "\\."}


def piece_tokens(deg, start, length, continued):
    """Jianpu tokens for [length] slots of [deg] (None for a rest) from slot [start] of a measure."""
    tokens = []
    if deg is None:
        pos, end = start, start + length
        while pos < end:
            step = min(SLOTS - pos % SLOTS, end - pos)
            tokens.append("0" if step == SLOTS else "0" + FRACTIONS[step])
            pos += step
        return tokens
    if not continued and start % SLOTS == 0 and length == SLOTS + SLOTS // 2:
        return [deg + "."]
    pos, end = start, start + length
    while pos < end:
        step = min(SLOTS - pos % SLOTS, end - pos)
        if step == SLOTS:
            tokens.append("-" if continued else deg)
        else:
            if continued:
                tokens.append("~")
            tokens.append(deg + FRACTIONS[step])
        continued = True
        pos += step
    return tokens


def line_of(notes, low):
    """One note at a time from [notes] (start slot, end slot, pitch): the lowest at an onset when [low], else the
    highest, each cut where the next begins."""
    onsets = {}
    for s, e, p in notes:
        if e <= s:
            continue
        held = onsets.get(s)
        if held is None or (p < held[1] if low else p > held[1]):
            onsets[s] = (e, p)
    starts = sorted(onsets)
    out = []
    for i, s in enumerate(starts):
        e, p = onsets[s]
        if i + 1 < len(starts):
            e = min(e, starts[i + 1])
        out.append((s, e, p))
    return out


def melody_measures(line, first_bar, bars, slots_per_bar, major_tonic):
    measures = []
    idx = 0
    for bar in range(first_bar, first_bar + bars):
        b0, b1 = bar * slots_per_bar, (bar + 1) * slots_per_bar
        tokens, pos = [], b0
        while idx < len(line) and line[idx][1] <= b0:
            idx += 1
        j = idx
        while j < len(line) and line[j][0] < b1:
            s, e, p = line[j]
            s0, e0 = max(s, b0), min(e, b1)
            if s0 > pos:
                tokens += piece_tokens(None, pos - b0, s0 - pos, False)
            tokens += piece_tokens(degree(p, major_tonic), s0 - b0, e0 - s0, s < b0)
            pos = e0
            j += 1
        if pos < b1:
            tokens += piece_tokens(None, pos - b0, b1 - pos, False)
        measures.append(" ".join(tokens))
    return measures


def chord_name(chord, capo, key_tonic, key_mode):
    if chord is None:
        return "_"
    root, suffix = chord
    return harmony.spelled(root - capo, key_tonic, key_mode) + suffix


def chord_measures(beat_chords, first_bar, bars, beats_per_bar, names):
    measures = []
    for bar in range(first_bar, first_bar + bars):
        beats = [names(beat_chords[b]) if 0 <= b < len(beat_chords) else "_"
                 for b in range(bar * beats_per_bar, (bar + 1) * beats_per_bar)]
        if len(set(beats)) == 1:
            measures.append(beats[0])
            continue
        half = beats_per_bar // 2
        if beats_per_bar % 2 == 0 and len(set(beats[:half])) == 1 and len(set(beats[half:])) == 1:
            measures.append(f"{beats[0]} {beats[half]}")
            continue
        measures.append(" ".join("." if i and b == beats[i - 1] else b for i, b in enumerate(beats)))
    return measures


DRUM_ROWS = [
    ("CR", (49, 52, 55, 57)), ("RD", (51, 53, 59)), ("HH", (42, 44, 46)),
    ("SD", (37, 38, 39, 40)), ("T", (41, 43, 45, 47, 48, 50)), ("BD", (35, 36)),
]


def drum_lines(hits, first_bar, bars, slots_per_bar, per_line=4):
    """Tab rows for [hits] (slot, key), a system per [per_line] measures; empty when no hit falls in the span."""
    lo, hi = first_bar * slots_per_bar, (first_bar + bars) * slots_per_bar
    span = [(s, k) for s, k in hits if lo <= s < hi]
    if not span:
        return []
    rows = [(label, keys) for label, keys in DRUM_ROWS if any(k in keys for _, k in span)]
    grid = {label: ["-"] * (hi - lo) for label, _ in rows}
    for s, k in span:
        for label, keys in rows:
            if k in keys:
                grid[label][s - lo] = "x"
    out = []
    for m0 in range(0, bars, per_line):
        m1 = min(bars, m0 + per_line)
        if out:
            out.append("")  # a blank line between systems; every system repeats the rows, which is what ends one
        for label, _ in rows:
            cells = grid[label]
            measures = ["".join(cells[m * slots_per_bar:(m + 1) * slots_per_bar]) for m in range(m0, m1)]
            out.append(f"{label}|" + "|".join(measures) + "|")
    return out


def bar_lines(measures, per_line=4):
    return ["| " + " | ".join(measures[i:i + per_line]) + " |" for i in range(0, len(measures), per_line)]


def write_song(song, key, beats_per_bar, tempo, sections, tracks, per_track):
    """The song markdown. [key] is the written (tonic, mode); [sections] (name, first bar, bars) in play order;
    [per_track] maps a track name to a function giving the lines of a section (first bar, bars). Sections whose lines
    match exactly share one notation, named for the first and listing them all under `-sections:`."""
    names = harmony.NAMES_FLAT if (key[0] if key[1] == "Major" else (key[0] + 3) % 12) in harmony.FLAT_MAJOR_TONICS \
        else harmony.NAMES_SHARP
    out = [f"# {song.title}"]
    if song.artist:
        out.append(song.artist)
    out += ["", f"Key: {names[key[0]]} {key[1]}", f"Time: {beats_per_bar}/4", f"Tempo: {round(tempo)}",
            f"Capo: {song.capo}" if song.capo else "Capo:", "Arrangement:"]
    seen = set()
    for name, _, bars in sections:
        out.append(f"    {name}" if name in seen else f"    {name}: {bars}")
        seen.add(name)
    for track in tracks:
        out += ["", f"## {track.name} ({track.type})"]
        groups = {}  # lines -> section names playing them, first heard first
        for name, first, bars in sections:
            if any(name in named for named in groups.values()):
                continue
            lines = tuple(per_track[track.name](first, bars))
            if lines:
                groups.setdefault(lines, []).append(name)
        for lines, named in groups.items():
            out += ["", f"{named[0]}:"] + list(lines)
            if len(named) > 1:
                out.append("-sections: " + ", ".join(named))
    return "\n".join(out) + "\n"
