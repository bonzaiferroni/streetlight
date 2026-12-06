"""Plays the band along every song (or those named), writes the takes and a timeline for the review page, and scores
each member against the performer's truth.

    ../../data/listen/venv/bin/python run.py [song ...] [--style member=style ...]
"""
import json
import os
import sys

import numpy as np
import soundfile as sf

import band as bd
import chart as ch
import songs
import tones as tn

OUT = os.environ.get("BAND_OUT", "../../data/band")
CONSONANT = {0, 3, 4, 5, 7, 8, 9}     # interval classes heard as at rest against the line (unison for a doubling)


def truth_chord_at(truth, t):
    for c in truth["chords"]:
        if c["start"] <= t < c["end"]:
            return c
    return None


def truth_melody_at(truth, t):
    for n in truth["melody"]:
        if n["start"] <= t < n["end"]:
            return n["midi"]
    return None


def scores(truth, c, parts):
    """Per member: share of its sounding time on tones of the true chord (bass, keys), or consonant with the true line
    (harmony), sampled every 20 ms from the band's joining to the end."""
    out = {}
    bpb = truth["beatsPerBar"]
    join = c.beats[min(len(c.beats) - 1, (c.settings.lead_bars + c.settings.join_bars) * bpb)]
    for member in ("bass", "keys", "harmony"):
        if member not in parts:
            continue
        good = total = 0
        for t in np.arange(join, truth["end"], 0.02):
            sounding = [n for n in parts[member] if n.start <= t < n.end]
            if not sounding:
                continue
            if member == "harmony" and truth["melody"]:
                line = truth_melody_at(truth, t)
                if line is None:
                    total += len(sounding)
                    continue
                good += sum(((n.midi - line) % 12) in CONSONANT and n.midi != line for n in sounding)
            else:
                chord = truth_chord_at(truth, t)
                if chord is None:
                    continue
                tones_ = {(chord["root"] + i) % 12 for i in ch.QUALITIES[chord["quality"]]}
                good += sum(n.midi % 12 in tones_ for n in sounding)
            total += len(sounding)
        out[member] = round(good / total, 3) if total else None
    if "harmony" in parts and truth["melody"]:
        sung = [n for n in truth["melody"] if n["start"] > join]
        lags = []
        for n in sung:
            hits = [h.start - n["start"] for h in parts["harmony"] if -0.05 < h.start - n["start"] < 0.4]
            if hits:
                lags.append(min(hits))
        out["harmonyCover"] = round(len(lags) / max(1, len(sung)), 3)
        out["harmonyLagMs"] = round(float(np.median(lags)) * 1000) if lags else None
    beats = np.array(c.beats)
    true = np.array([b for b in truth["beats"] if join <= b <= truth["end"]])
    if len(true):
        err = np.array([beats[np.argmin(np.abs(beats - b))] - b for b in true])
        out["beatMaeMs"] = round(float(np.mean(np.abs(err))) * 1000)
    out["endBeat"] = round(c.beats[min(c.end_beat, len(c.beats) - 1)] - truth["end"], 2)
    out["falseRests"] = sum(1 for k in range(1, c.end_beat) if c.resting[k] and not c.resting[k - 1])
    return out


def timeline(truth, c, parts, heard):
    names = lambda i: None if i is None else songs.chord_name(*ch.CHORDS[i])
    step = max(1, int(0.05 * tn.SR / 256))
    return {
        "truth": truth,
        "beats": c.beats,
        "downbeat": c.downbeat,
        "endBeat": c.end_beat,
        "resting": [i for i, r in enumerate(c.resting) if r],
        "join": (c.settings.lead_bars + c.settings.join_bars) * c.settings.beats_per_bar,
        "chords": [names(i) for i in c.committed],
        "heardChords": [None] + [names(i) for i in c.heard_chords],
        "keys": [None if k is None else songs.chord_name(*ch.KEYS[k]) for k in c.keys],
        "sung": [{"start": n.heard, "end": n.end, "midi": n.midi} for n in c.sung],
        "pitch": [{"t": round(float(t), 3), "midi": None if np.isnan(p) else round(float(p), 2)}
                  for t, p in zip(heard.ready[::step], heard.pitch[::step])],
        "parts": {m: [{"start": round(n.start, 3), "end": round(n.end, 3), "midi": n.midi, "kind": n.kind,
                       "velocity": round(n.velocity, 2)} for n in notes] for m, notes in parts.items()},
    }


LEVELS = {"drums": 0.9, "click": 0.7, "bass": 0.8, "keys": 0.7, "harmony": 0.55}


def take(name, styles=None, members=bd.MEMBERS, tag="", note=""):
    song = songs.SONGS[name]
    p = songs.perform(song)
    settings = bd.Settings(song.ui_bpm, song.beats_per_bar, members=members, sings="voice" in song.parts,
                           plays="guitar" in song.parts, **(styles or {}))
    c, parts, audio, heard = bd.play(p.samples, settings)
    band = sum(LEVELS[m] * a for m, a in audio.items())
    mix = p.samples + band
    peak = np.max(np.abs(mix)) + 1e-9
    folder = f"{OUT}/takes/{name}{tag}"
    os.makedirs(folder, exist_ok=True)
    sf.write(f"{folder}/performer.wav", p.samples / peak, tn.SR)
    sf.write(f"{folder}/band.wav", band / peak, tn.SR)
    sf.write(f"{folder}/mix.wav", mix / peak, tn.SR)
    for m, a in audio.items():
        sf.write(f"{folder}/{m}.wav", LEVELS[m] * a / peak, tn.SR)
    result = scores(p.truth, c, parts)
    data = timeline(p.truth, c, parts, heard)
    data["scores"] = result
    data["settings"] = settings.__dict__ | {"members": list(settings.members)}
    json.dump(data, open(f"{folder}/timeline.json", "w"))
    index_path = f"{OUT}/takes/index.json"
    index = json.load(open(index_path)) if os.path.exists(index_path) else {}
    index[f"{name}{tag}"] = {"song": name, "note": note or song_note(song), "stems": list(audio), "scores": result,
                             "settings": data["settings"]}
    json.dump(dict(sorted(index.items())), open(index_path, "w"), indent=1)
    return result


def song_note(song):
    tempo = f"{song.bpm(0):.0f}→{song.bpm(len(song.chart) * song.beats_per_bar - 1):.0f} bpm" \
        if abs(song.bpm(0) - song.bpm(len(song.chart) * song.beats_per_bar - 1)) > 1 else f"{song.bpm(0):.0f} bpm"
    parts = " + ".join(song.parts)
    extra = []
    if song.modulate:
        extra.append("key lifts a step")
    if song.stop_bar:
        extra.append(f"stops at bar {song.stop_bar}")
    if song.ui_bpm != song.bpm(0):
        extra.append(f"UI says {song.ui_bpm:.0f}")
    meter = f"{song.beats_per_bar}/4"
    return ", ".join([parts, meter, tempo] + extra)


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    styles = dict(a[2:].split("=") for a in sys.argv[1:] if a.startswith("--"))
    styles = {f"{k}_style": v for k, v in styles.items()}
    for name in args or songs.SONGS:
        print(name, take(name, styles))
