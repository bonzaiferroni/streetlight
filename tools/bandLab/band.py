"""The band: a conductor that follows the performer causally (beats, chart, sung line, energy, the end) and the members
that play from what it has committed. Every decision for a sound at second t is made from frames ready by t − LATENCY.
"""
from dataclasses import dataclass, field

import numpy as np

import chart as ch
import ear
import follow as fl
import tones as tn

BEAT = dict(phase_gain=0.8, period_gain=0.5)
CHART = dict(span="bar")
MEMBERS = ("drums", "bass", "keys", "harmony")


@dataclass
class Note:
    start: float
    end: float
    midi: int
    velocity: float = 1.0
    kind: str = ""              # drum piece, or keys/harmony style


@dataclass
class Settings:
    ui_bpm: float
    beats_per_bar: int
    members: tuple = MEMBERS
    lead_bars: int = 2           # drummer (or a click) alone before the performer
    join_bars: int = 2           # performer alone with the drums before the others join
    keys_style: str = "comp"     # "comp" or "pad"
    harmony_style: str = "shadow"  # "shadow", "third", "held", "memory" or "ooh"
    bass_style: str = "root5"    # "root", "root5" or "walk"
    sings: bool = True           # the performer's word: a voice is in the take
    plays: bool = True           # the performer's word: an instrument is in the take


@dataclass
class Sung:
    """A note of the performer's line as the conductor confirmed it."""
    heard: float                 # when the conductor was sure of it
    end: float
    midi: float                  # register-folded pitch
    pc: int


@dataclass
class Conductor:
    beats: list
    downbeat: int                # band beat index of the first downbeat
    heard_chords: list
    committed: list              # chord index the band plays on beat k (None before it knows)
    keys: list
    sung: list
    energy: list                 # per beat, performer loudness against the take so far
    resting: list                # per beat: the band lays out, the performer having gone still
    end_beat: int                # first beat of the rest that lasts to the end
    settings: Settings

    def bar_position(self, k):
        return (k - self.downbeat) % self.settings.beats_per_bar


def sung_notes(heard, voicing=0.45, confirm_frames=3, release_frames=2, floor=0.003, hold=0.8):
    """The performer's line as confirmed live: a pitch class held for [confirm_frames] frames of salience over
    [voicing] starts a note; the note holds while the pitch stays within [hold] semitones of it, through vibrato, and its
    salience above half of [voicing]."""
    notes = []
    candidate, count, current, quiet = None, 0, None, 0
    register = []
    for i in range(len(heard.pitch)):
        # a note sounding holds down to half the salience that starts one
        level = voicing * (0.5 if current is not None else 1.0)
        p = heard.pitch[i] if heard.salience[i] > level and heard.rms[i] > floor else np.nan
        t = heard.ready[i]
        if np.isnan(p):
            quiet += 1
            candidate, count = None, 0
            if current is not None and quiet >= release_frames:
                current.end = t
                notes.append(current)
                current = None
            continue
        quiet = 0
        center = np.median(register[-200:]) if register else 64
        folded = p + 12 * np.round((center - p) / 12)
        register.append(folded)
        pc = int(np.round(p)) % 12
        if current is not None and abs((p - current.pc + 6) % 12 - 6) < hold:
            candidate, count = None, 0
            continue
        if pc == candidate:
            count += 1
        else:
            candidate, count = pc, 1
        if count >= confirm_frames:
            if current is not None:
                current.end = t
                notes.append(current)
            current = Sung(t, t, float(np.round(folded)), pc)
            candidate, count = None, 0
    if current is not None:
        current.end = heard.ready[-1]
        notes.append(current)
    return notes


def conduct(samples, settings):
    heard = ear.hear(samples)
    bpb = settings.beats_per_bar
    period = 60 / settings.ui_bpm
    listen_from = settings.lead_bars * bpb * period - 0.1
    until = len(samples) / ear.SR
    clock = fl.DpFollower(**BEAT).run(heard, period, 0.0, until, listen_from)
    beats = clock.beats
    heard_chords, committed, keys = ch.ChartFollower(**CHART).run(heard, beats, bpb, 0, listen_from + 0.05, 0)
    # committed[k] was decided before beat k+1: shift so plays[k] is the chord for beat k
    plays = [None] + committed
    energy = beat_energy(heard, beats)
    resting = rests_of(heard, beats, listen_from + 2 * bpb * period, bpb, settings.plays)
    end_beat = len(beats)
    while end_beat > 0 and resting[end_beat - 1]:
        end_beat -= 1
    sung = sung_notes(heard, voicing=0.5 if settings.plays else 0.45) if settings.sings else []
    return Conductor(beats, 0, heard_chords, plays, [None] + keys, sung, energy, resting, end_beat, settings), heard


def beat_energy(heard, beats):
    out = []
    loud = []
    for k in range(len(beats)):
        sel = (heard.ready <= beats[k] - fl.LATENCY) & (heard.ready > beats[k] - fl.LATENCY - 2 * (beats[1] - beats[0]))
        level = float(np.sqrt(np.mean(heard.rms[sel] ** 2))) if sel.any() else 0.0
        if level > 0:
            loud.append(level)
        typical = np.percentile(loud, 70) if len(loud) > 4 else level or 1.0
        out.append(np.clip(level / (typical + 1e-9), 0, 1.5))
    return out


def rests_of(heard, beats, after, beats_per_bar, plays=True, strong=1.5):
    """Per beat, whether the band lays out: from the first beat committed once the performer has gone still (past their
    longest gap between onsets of the last eight bars by half a beat when they play, by a beat when they only sing)
    to the first downbeat after they are heard again."""
    env = fl.envelope_of(heard)
    peaks = (env > strong) & (env >= np.roll(env, 1)) & (env >= np.roll(env, -1)) & (heard.ready > after - 4)
    onsets = []
    for t in heard.times[peaks]:
        if not onsets or t - onsets[-1] > 0.08:
            onsets.append(t)
    onsets = np.array(onsets)
    resting = [False] * len(beats)
    rest = False
    for k in range(2, len(beats)):
        now = beats[k] - fl.LATENCY
        if now < after:
            continue
        period = beats[k] - beats[k - 1]
        seen = onsets[(onsets <= now - 0.03) & (onsets > now - 32 * period)]
        if len(seen) < 4:
            continue
        gap = (now - seen[-1]) / period
        if rest:
            rest = not (gap < 1.0 and k % beats_per_bar == 0)
        else:
            gaps = np.diff(seen) / period
            rest = gap > max(1.5, gaps.max() + (0.5 if plays else 1.0))
        resting[k] = rest
    return resting


# --- members -------------------------------------------------------------------------------------------------------

def drums(c):
    s = c.settings
    bpb = s.beats_per_bar
    out = []
    lead = s.lead_bars * bpb
    for k in range(len(c.beats) - 1):
        if c.resting[k]:
            continue
        b, nxt = c.beats[k], c.beats[k + 1]
        half = (nxt - b) / 2
        pos = c.bar_position(k)
        bar = (k - c.downbeat) // bpb
        drive = 0.55 if k < lead else 0.6 + 0.4 * min(1.0, c.energy[k])
        last_bar_of_phrase = bar >= s.lead_bars and (bar - s.lead_bars) % 8 == 7
        if k == lead or (bar >= s.lead_bars and (bar - s.lead_bars) % 8 == 0 and pos == 0):
            out.append(Note(b, b + 1, 0, 0.9, "crash"))
        if last_bar_of_phrase and pos >= bpb - 1:
            # a fill across the last beat of the phrase
            for j, piece in enumerate(("snare", "snare", "tom", "tom")):
                out.append(Note(b + j * half / 2, b + j * half / 2 + 0.2, 0, drive * (0.7 + 0.1 * j), piece))
            continue
        if bpb == 4:
            if pos in (0, 2):
                out.append(Note(b, b + 0.3, 0, drive, "kick"))
            if pos == 2 and k >= lead:
                out.append(Note(b + half, b + half + 0.3, 0, drive * 0.6, "kick"))
            if pos in (1, 3):
                out.append(Note(b, b + 0.3, 0, drive * (0.8 if k >= lead else 0.6), "snare" if k >= lead else "rim"))
        else:
            if pos == 0:
                out.append(Note(b, b + 0.3, 0, drive, "kick"))
            else:
                out.append(Note(b, b + 0.3, 0, drive * 0.6, "snare" if k >= lead else "rim"))
        out.append(Note(b, b + 0.05, 0, drive * (0.9 if pos == 0 else 0.7), "hat"))
        out.append(Note(b + half, b + half + 0.05, 0, drive * 0.45, "hat"))
    return out


def click(c):
    lead = c.settings.lead_bars * c.settings.beats_per_bar
    return [Note(c.beats[k], c.beats[k] + 0.05, 0, 1.0 if c.bar_position(k) == 0 else 0.6, "click")
            for k in range(min(lead, len(c.beats)))]


def joined(c, k):
    s = c.settings
    return (s.lead_bars + s.join_bars) * s.beats_per_bar <= k and not c.resting[k] and c.committed[k] is not None


def chord_tones(index):
    root, quality = ch.CHORDS[index]
    return [(root + i) % 12 for i in ch.QUALITIES[quality]]


def nearest(pc, around):
    return around + ((pc - around + 6) % 12) - 6


def bass(c):
    s = c.settings
    bpb = s.beats_per_bar
    out = []
    previous = 36
    for k in range(len(c.beats) - 1):
        if not joined(c, k):
            continue
        b, nxt = c.beats[k], c.beats[k + 1]
        pos = c.bar_position(k)
        chord = c.committed[k]
        root, quality = ch.CHORDS[chord]
        fifth = (root + 7) % 12
        drive = 0.7 + 0.3 * min(1.0, c.energy[k])
        if pos == 0 or chord != c.committed[k - 1] or not joined(c, k - 1):
            note = nearest(root, previous)
            note = note + 12 if note < 28 else note - 12 if note > 45 else note
            out.append(Note(b, nxt if s.bass_style == "root" else b + (nxt - b) * 0.95, note, drive))
            previous = note
        elif s.bass_style != "root" and bpb == 4 and pos == 2:
            note = nearest(fifth, previous)
            note = note + 12 if note < 28 else note - 12 if note > 45 else note
            out.append(Note(b, b + (nxt - b) * 0.9, note, drive * 0.85))
        elif s.bass_style == "walk" and pos == bpb - 1 and k + 1 < len(c.committed) and c.committed[k + 1] is not None:
            # approach the next bar's root from a step below or above; known only as the loop predicts it
            target = nearest(ch.CHORDS[c.committed[k + 1]][0], previous)
            step = target - 1 if target - previous > 0 else target + 1
            out.append(Note(b + (nxt - b) / 2, nxt, step, drive * 0.7))
        if s.bass_style == "root5" and bpb == 4 and pos in (1, 3):
            out.append(Note(b + (nxt - b) / 2, nxt, previous, drive * 0.6))
    return out


def voicing(pcs, previous, low=52, high=67):
    """Three or four notes of [pcs] between [low] and [high], moving least from [previous]."""
    best = None
    candidates = [[m for m in range(low, high + 1) if m % 12 == pc] for pc in pcs]
    for a in candidates[0]:
        for b in candidates[1]:
            for d in candidates[2]:
                chord = sorted({a, b, d})
                if chord[-1] - chord[0] > 12:
                    continue
                cost = sum(min(abs(x - y) for y in previous) for x in chord) if previous else abs(np.mean(chord) - 60)
                if best is None or cost < best[0]:
                    best = (cost, chord)
    return best[1]


def keys(c):
    s = c.settings
    bpb = s.beats_per_bar
    out = []
    previous = None
    for k in range(len(c.beats) - 1):
        if not joined(c, k):
            continue
        b, nxt = c.beats[k], c.beats[k + 1]
        pos = c.bar_position(k)
        chord = c.committed[k]
        changed = chord != c.committed[k - 1]
        drive = 0.7 + 0.3 * min(1.0, c.energy[k])
        if s.keys_style == "pad":
            if pos == 0 or changed:
                end_k = k + 1
                while end_k < len(c.committed) - 1 and joined(c, end_k) and c.committed[end_k] == chord and \
                        c.bar_position(end_k) != 0:
                    end_k += 1
                previous = voicing(chord_tones(chord), previous)
                for m in previous:
                    out.append(Note(b, c.beats[end_k] + 0.05, m, drive, "pad"))
            continue
        # comp: the chord on 1, stabs on the off-beats of 2 and 4 (or 2 and 3 in three)
        hits = []
        if pos == 0 or changed:
            hits.append((b, nxt - (nxt - b) * 0.1, 1.0))
        if (bpb == 4 and pos in (1, 3)) or (bpb == 3 and pos in (1, 2)):
            hits.append((b + (nxt - b) / 2, nxt, 0.6))
        for start, end, accent in hits:
            if pos == 0 or changed or previous is None:
                previous = voicing(chord_tones(chord), previous)
            for m in previous:
                out.append(Note(start, end, m, drive * accent, "comp"))
    return out


def harmony(c):
    """A second voice on the performer's line, as it is confirmed: "third" a diatonic third above, "shadow" the
    nearest chord tone above the melody (a diatonic third when the melody is not a chord tone), "memory" the shadow
    sung on time where the line repeats its last pass, "held" the shadow only on notes held a quarter second, "ooh" two
    chord tones held under the line while it sings."""
    s = c.settings
    if s.harmony_style == "ooh" or not s.sings:
        return oohs(c)
    out, handled = [], set()
    if s.harmony_style == "memory":
        out, handled = remembered(c)
    beats = np.array(c.beats)
    for i, note in enumerate(c.sung):
        if i in handled:
            continue
        k = int(np.searchsorted(beats, note.heard)) - 1
        start = note.heard + fl.LATENCY
        if k < 0 or not joined(c, k) or c.keys[k] is None or note.end - start < 0.08:
            continue
        if s.harmony_style == "held":
            start = note.heard + HELD
            if note.end - start < 0.15:
                continue
        out.append(Note(start, note.end + fl.LATENCY, harmony_note(c, k, int(note.midi)), 0.8, "oo"))
    return out


HELD = 0.25     # how long a sung note must hold before the "held" harmony joins it


def harmony_note(c, k, melody):
    tonic, mode = ch.KEYS[c.keys[k]]
    scale = [(tonic + i) % 12 for i in ([0, 2, 4, 5, 7, 9, 11] if mode == "maj" else [0, 2, 3, 5, 7, 8, 10])]
    third = third_above(melody, scale)
    if c.settings.harmony_style != "third":
        tones_ = chord_tones(c.committed[k])
        above = [melody + d for d in range(3, 6) if (melody + d) % 12 in tones_]
        if melody % 12 in tones_ and above:
            third = above[0]
    return third - 12 if third > 76 else third     # a sixth below when the line climbs high


CONFIRM_DELAY = 0.09     # from a sung note's start to its confirmation, typically


def remembered(c, grid=0.25, need=0.7):
    """(harmony notes, indices of sung notes they cover): before each beat, the notes the line sang one loop ago at
    this place, harmonized on time when the last two bars matched that loop, shifted by how far the last two bars sat
    from it on the band's grid; each is kept only if the note is heard, and a different note heard instead is
    harmonized as it comes."""
    bpb = c.settings.beats_per_bar
    beats = np.array(c.beats)
    index = np.arange(len(beats))
    place = lambda t: float(np.interp(t, beats, index))
    history = [(round(place(n.heard - CONFIRM_DELAY) / grid) * grid, n.pc, n.midi, i, n) for i, n in enumerate(c.sung)]
    out, handled = [], set()
    for k in range(2, len(beats) - 1):
        if not joined(c, k):
            continue
        now = beats[k] - fl.LATENCY
        known = [h for h in history if h[4].heard <= now]
        recent = [h for h in known if k - 2 * bpb <= h[0] < k]
        if len(recent) < 3:
            continue
        best = None
        for bars in (2, 4, 8):
            lag = bars * bpb
            shifts = []
            for h in recent:
                near = [h[0] - lag - o[0] for o in known if o[1] == h[1] and abs(h[0] - lag - o[0]) <= 0.75]
                if near:
                    shifts.append(min(near, key=abs))
            rate = len(shifts) / len(recent)
            if rate >= need and (best is None or rate > best[1]):
                best = (lag, rate, float(np.median(shifts)))
        if best is None:
            continue
        lag, _, shift = best
        period = beats[k] - beats[k - 1]
        for q, pc, midi, _, source in [h for h in known if k <= h[0] + lag + shift < k + 1]:
            at = beats[k] + (q + lag + shift - k) * period
            length = source.end - (source.heard - CONFIRM_DELAY)
            heard = [(i, n) for i, n in enumerate(c.sung) if at - 0.1 <= n.heard - CONFIRM_DELAY <= at + 0.2]
            end = at + length
            if heard and heard[0][1].pc == pc:
                handled.add(heard[0][0])
                end = heard[0][1].end + fl.LATENCY
            elif heard:
                end = heard[0][1].heard + fl.LATENCY        # wrong guess: cut where the real note is confirmed
            else:
                end = min(end, at + 0.25 + fl.LATENCY)      # nothing came: cut once the note is overdue
            out.append(Note(at, end, harmony_note(c, k, int(midi)), 0.8, "oo-memory"))
    return out, handled


def third_above(midi, scale):
    pc = midi % 12
    if pc in scale:
        return midi + (scale[(scale.index(pc) + 2) % 7] - pc) % 12
    return midi + 3


def oohs(c):
    """Two chord tones held from chord change to chord change while the performer is singing."""
    out = []
    sung_at = (lambda t: any(n.heard <= t < n.end + 0.3 for n in c.sung)) if c.settings.sings else (lambda t: True)
    k = 0
    while k < len(c.beats) - 1:
        if not joined(c, k) or not sung_at(c.beats[k] - fl.LATENCY):
            k += 1
            continue
        chord = c.committed[k]
        end = k + 1
        while end < len(c.beats) - 1 and joined(c, end) and c.committed[end] == chord and sung_at(c.beats[end] - fl.LATENCY):
            end += 1
        tones_ = chord_tones(chord)
        for pc in tones_[1:]:
            out.append(Note(c.beats[k], c.beats[end], nearest(pc, 67), 0.6, "oo"))
        k = end
    return out


# --- rendering -----------------------------------------------------------------------------------------------------

def render(notes, member, seconds):
    out = np.zeros(int(seconds * tn.SR) + tn.SR * 3)
    for n in notes:
        if member == "drums":
            tn.add(out, n.start, tn.drum(n.kind, n.velocity))
        elif member == "bass":
            tn.add(out, n.start, tn.bass(n.midi, n.end - n.start + 0.05, n.velocity))
        elif member == "keys":
            tn.add(out, n.start, tn.keys(n.midi, n.end - n.start + 0.1, n.velocity, soft=n.kind == "pad"))
        elif member == "harmony":
            tn.add(out, n.start, tn.voice(n.midi, n.end - n.start, n.velocity * 0.6, vowel="oo", scoop=False, attack=0.06))
    return out[:int(seconds * tn.SR)]


def play(samples, settings):
    """(conductor, {member: notes}, {member: audio})."""
    c, heard = conduct(samples, settings)
    parts = {}
    if "drums" in settings.members:
        parts["drums"] = drums(c)
    else:
        parts["click"] = click(c)
    for member, fn in (("bass", bass), ("keys", keys), ("harmony", harmony)):
        if member in settings.members:
            parts[member] = fn(c)
    seconds = len(samples) / tn.SR
    audio = {m: render(n, "drums" if m == "click" else m, seconds) for m, n in parts.items()}
    return c, parts, audio, heard

