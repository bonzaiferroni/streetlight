"""MusicScribe: an authoritative transcription of a recording, for the listen lab to measure against.

    venv/bin/python scribe.py [--force] [name ...]

Reads input/<name>.<audio> and, when present, input/<name>.md, and writes output/<name>/ (see README.md). With no
names it scribes every recording in input/ whose output is missing or stale.
"""
import argparse
import datetime
import hashlib
import json
import math
import os
import re
import subprocess
import sys
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)

import harmony
import songfile

BUILD = 4
MODEL = "large"
DTYPE = "bfloat16"
CFG = 2.0
AUDIO = (".m4a", ".mp3", ".wav", ".flac", ".ogg", ".ogx", ".opus", ".aac")
MUSESCORE = os.environ.get("MUSCRIPTOR_MUSESCORE", os.path.expanduser("~/apps/musescore/squashfs-root/AppRun"))
INPUT, OUTPUT = os.path.join(HERE, "input"), os.path.join(HERE, "output")
SCALE_TOLERANCE = 0.04  # a given tempo within this of the detected one times a power of two rescales the beats


def sha(path):
    if not os.path.exists(path):
        return None
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()[:16]


def commit():
    try:
        return subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=HERE, capture_output=True,
                              text=True).stdout.strip() or None
    except OSError:
        return None


def recordings(names):
    found = {}
    for f in sorted(os.listdir(INPUT)):
        stem, ext = os.path.splitext(f)
        if ext.lower() in AUDIO and (not names or stem in names):
            found[stem] = os.path.join(INPUT, f)
    missing = set(names) - set(found)
    if missing:
        sys.exit(f"no recording in input/ for {', '.join(sorted(missing))}")
    return found


def is_current(name, audio, spec):
    meta = os.path.join(OUTPUT, name, f"{name}.scribe.json")
    if not os.path.exists(meta):
        return False
    m = json.load(open(meta))
    return m.get("build") == BUILD and m["audio"]["sha"] == sha(audio) and m["input"]["sha"] == sha(spec)


def decode(audio, folder):
    wav = os.path.join(folder, "audio.wav")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", audio, "-ar", "44100", "-ac", "2", wav], check=True)
    return wav


def corrections(song, grid):
    """ExportOptions fields that carry the input's tempo, meter and downbeat onto the detected grid."""
    out = {}
    if song.time:
        out["beats_per_bar"] = song.time
    if song.downbeat is not None:
        out["first_downbeat"] = song.downbeat
    if song.tempo:
        detected = grid.bpm if grid else None
        if detected:
            k = round(math.log2(song.tempo / detected))
            if abs(song.tempo / (detected * 2 ** k) - 1) < SCALE_TOLERANCE:
                if k:
                    out["beat_scale"] = float(2 ** k)
                return out
        out["bpm"] = song.tempo
    return out


def timeline(grid):
    """A function from seconds of the recording to beats from bar 1's downbeat."""
    import numpy as np
    delay = grid.onset_delay or 0.0
    if grid.steady or grid.beats is None:
        period = 60.0 / grid.bpm
        return lambda t: (t - delay - grid.first_downbeat) / period
    beats = np.asarray(grid.beats, dtype=float)
    zero = int(np.argmin(np.abs(beats - grid.first_downbeat)))
    positions = np.arange(len(beats)) - zero

    def at(t):
        t = t - delay
        if t < beats[0]:
            return positions[0] + (t - beats[0]) / (beats[1] - beats[0])
        if t > beats[-1]:
            return positions[-1] + (t - beats[-1]) / (beats[-1] - beats[-2])
        return float(np.interp(t, beats, positions))
    return at


def engrave(midi_bytes, quantized, folder):
    from pathlib import Path
    from muscriptor.utils.sheets import write_sheets
    written = write_sheets(midi_bytes, Path(folder) / "sheets", musescore=MUSESCORE, quantized=quantized)
    xml = [p for p in written if str(p).endswith((".musicxml", ".xml"))]
    return xml[0].read_text() if xml else None


KERN = """
import sys, verovio
tk = verovio.toolkit()
tk.setInputFrom("musicxml-hum")
if tk.loadData(sys.stdin.read()):
    sys.stdout.write(tk.getHumdrumBuffer())
"""
TEXT_DIRECTION = re.compile(r"<direction\b(?:(?!</direction>).)*?<(?:words|metronome)\b.*?</direction>", re.S)


def kern(musicxml):
    """The **kern of [musicxml], converted in a process of its own, since Verovio aborts on some scores; a score it
    refuses is tried again without its text and tempo directions."""
    for xml in (musicxml, TEXT_DIRECTION.sub("", musicxml)):
        run = subprocess.run([sys.executable, "-c", KERN], input=xml, capture_output=True, text=True)
        if run.returncode == 0 and run.stdout.strip():
            return run.stdout
    return None


def song_markdown(song, notes, grid, total_bars):
    """The song file: notes are (start, end, pitch, instrument) in beats from bar 1."""
    beats_per_bar = grid.beats_per_bar or 4
    counts = {}
    for n in notes:
        counts[n[3]] = counts.get(n[3], 0) + 1
    tracks = song.tracks or songfile.default_tracks(counts)
    pitched = [n for n in notes if n[3] != "drums"]
    if song.key:
        concert = ((song.key[0] + song.capo) % 12, song.key[1])
        confidence = None
    else:
        tonic, mode, confidence = harmony.key_of(pitched)
        concert = (tonic, mode)
    written = ((concert[0] - song.capo) % 12, concert[1])
    major_tonic = (written[0] if written[1] == "Major" else written[0] + 3) % 12
    if song.arrangement:
        sections, bar = [], 0
        for name in song.arrangement:
            first = next((f for n, f, _ in sections if n == name), bar)
            sections.append((name, first, song.sections[name].bars))
            bar += song.sections[name].bars
    else:
        sections = [("Song", 0, total_bars)]
    slots_per_bar = beats_per_bar * songfile.SLOTS
    bass = [n for n in pitched if "bass" in n[3]]
    present = set(counts)
    per_track, assigned = {}, {}
    for track in tracks:
        chosen = songfile.instruments_of(track, present)
        assigned[track.name] = chosen
        mine = [n for n in notes if n[3] in chosen]
        if track.type == "Chords":
            beat_chords = harmony.chords_of(mine, bass, total_bars * beats_per_bar, beats_per_bar)
            label = lambda c: songfile.chord_name(c, song.capo, *written)
            per_track[track.name] = (lambda bc, lb: lambda first, bars: songfile.bar_lines(
                songfile.chord_measures(bc, first, bars, beats_per_bar, lb)))(beat_chords, label)
        elif track.type == "Drums":
            hits = [(round(s * songfile.SLOTS), p) for s, _, p, i in mine if i == "drums"]
            per_track[track.name] = (lambda h: lambda first, bars: songfile.drum_lines(
                h, first, bars, slots_per_bar))(hits)
        elif track.type == "Melody":
            slotted = [(round(s * songfile.SLOTS), max(round(e * songfile.SLOTS), round(s * songfile.SLOTS) + 1),
                        p - song.capo) for s, e, p, i in mine if i != "drums"]
            low = any("bass" in i for i in chosen)
            line = songfile.line_of(slotted, low)

            def lines(first, bars, line=line):
                if not any(first * slots_per_bar <= s < (first + bars) * slots_per_bar for s, _, _ in line):
                    return []
                return songfile.bar_lines(songfile.melody_measures(line, first, bars, slots_per_bar, major_tonic))
            per_track[track.name] = lines
        else:
            per_track[track.name] = lambda first, bars: []
    tempo = song.tempo or grid.bpm
    text = songfile.write_song(song, written, beats_per_bar, tempo, sections, tracks, per_track)
    names = harmony.NAMES_FLAT if major_tonic in harmony.FLAT_MAJOR_TONICS else harmony.NAMES_SHARP
    found = {"key": f"{names[written[0]]} {written[1]}", "key_confidence": confidence, "tempo": round(tempo, 2),
             "beats_per_bar": beats_per_bar, "tracks": assigned}
    return text, found, tracks


def transcription(model, wav, folder, audio_sha, instruments):
    """MuScriptor's note events for [wav], listening for [instruments] when given (else for any), kept in [folder] so a
    later step's failure costs no second run."""
    from muscriptor import NoteEndEvent, NoteStartEvent
    cache = os.path.join(folder, ".transcription.json")
    settings = {"audio": audio_sha, "model": MODEL, "dtype": DTYPE, "cfg": CFG, "instruments": instruments}
    if os.path.exists(cache):
        held = json.load(open(cache))
        if held["settings"] == settings:
            events = []
            for s, e, p, i, index in held["notes"]:
                start = NoteStartEvent(pitch=p, start_time=s, index=index, instrument=i)
                events += [start, NoteEndEvent(end_time=e, start_event=start)]
            return events, True
    events = [ev for ev in model().transcribe(audio=wav, cfg_coef=CFG, instruments=instruments)
              if isinstance(ev, (NoteStartEvent, NoteEndEvent))]
    notes = [[ev.start_event.start_time, ev.end_time, ev.start_event.pitch, ev.start_event.instrument,
              ev.start_event.index] for ev in events if isinstance(ev, NoteEndEvent)]
    with open(cache, "w") as f:
        json.dump({"settings": settings, "notes": notes}, f)
    return events, False


STEM_OF = {"voice": "vocals", "drums": "drums", "acoustic_bass": "bass", "electric_bass": "bass", "contrabass": "bass",
           "acoustic_guitar": "guitar", "clean_electric_guitar": "guitar", "distorted_electric_guitar": "guitar",
           "acoustic_piano": "piano", "electric_piano": "piano", "organ": "piano"}
STEM_WORDS = {"voc": "vocals", "voice": "vocals", "sing": "vocals", "drum": "drums", "bass": "bass",
              "guitar": "guitar", "piano": "piano", "keys": "piano"}


def stem_of(track, instruments):
    """The HTDemucs stem that holds [track]: the one most of its [instruments] fall in, else the one its name suggests."""
    votes = {}
    for i in instruments:
        votes[STEM_OF.get(i, "other")] = votes.get(STEM_OF.get(i, "other"), 0) + 1
    if votes:
        return max(votes, key=votes.get)
    name = track.name.lower()
    return next((stem for word, stem in STEM_WORDS.items() if word in name), "other")


def separate(wav, folder, tracks, assigned):
    """An Opus file per track in [folder]/stems, cut from the recording by HTDemucs 6s."""
    import shutil
    import soundfile as sf
    import torch
    from demucs.apply import apply_model
    from demucs.pretrained import get_model
    torch.cuda.empty_cache()
    m = get_model("htdemucs_6s").to("cuda").eval()
    x, rate = sf.read(wav, dtype="float32", always_2d=True)
    x = torch.from_numpy(x.T.copy())
    mean, std = x.mean(), x.std()
    with torch.no_grad():
        out = apply_model(m, ((x - mean) / std)[None].to("cuda"), shifts=1, split=True, overlap=0.25,
                          progress=False, device="cuda")[0]
    out = (out * std + mean).cpu().numpy()
    stems = os.path.join(folder, "stems")
    shutil.rmtree(stems, ignore_errors=True)
    os.makedirs(stems)
    written = {}
    for track in tracks:
        stem = stem_of(track, assigned.get(track.name, []))
        wav = os.path.join(stems, f"{track.name}.wav")
        sf.write(wav, out[m.sources.index(stem)].T, rate)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", wav, "-c:a", "libopus", "-b:a", "128k",
                        os.path.join(stems, f"{track.name}.ogg")], check=True)
        os.remove(wav)
        written[track.name] = stem
    del m
    torch.cuda.empty_cache()
    return written


def scribe(model, name, audio, spec):
    from muscriptor import NoteEndEvent, NoteStartEvent
    from muscriptor.utils.midi import ExportOptions, resolve_grid
    folder = os.path.join(OUTPUT, name)
    os.makedirs(folder, exist_ok=True)
    song = songfile.read_input(open(spec).read(), name) if os.path.exists(spec) else songfile.SongInput(title=name)
    steps = {}
    with tempfile.TemporaryDirectory(prefix="scribe-") as tmp:
        t = time.time()
        wav = decode(audio, tmp)
        steps["decode"] = time.time() - t

        t = time.time()
        detected = model().detect_beat_grid_for(wav)
        steps["beats"] = time.time() - t

        t = time.time()
        # unguided, the model can miss a part it has not settled on: a voice for half a take
        named = [t.instruments for t in song.tracks]
        instruments = sorted({i for n in named for i in n}) if named and all(named) else None
        events, cached = transcription(model, wav, folder, sha(audio), instruments)
        steps["transcribe"] = time.time() - t

        onsets = [ev.start_time for ev in events if isinstance(ev, NoteStartEvent)]
        if detected is not None:
            detected = detected.with_onset_delay(onsets)
        fix = corrections(song, detected)
        raw_mid = model().events_to_midi_bytes(iter(events), beat_grid=detected, export=ExportOptions(**fix))
        quantize = ExportOptions(**fix, quantize=True)
        mid = model().events_to_midi_bytes(iter(events), beat_grid=detected, export=quantize)
        grid = resolve_grid(detected, quantize, onsets)

        t = time.time()
        musicxml = engrave(mid, grid.beat_subdivision is not None, tmp)
        steps["engrave"] = time.time() - t
        t = time.time()
        krn = kern(musicxml) if musicxml else None
        steps["kern"] = time.time() - t
        wav_for_stems = os.path.join(folder, ".stems-source.wav")
        os.replace(wav, wav_for_stems)

    starts, notes = {}, []
    for ev in events:
        if isinstance(ev, NoteStartEvent):
            starts[ev.index] = ev
        else:
            s = ev.start_event
            notes.append((s.start_time, ev.end_time, s.pitch, s.instrument))
    notes.sort()
    at = timeline(grid)
    in_beats = [(at(s), at(e), p, i) for s, e, p, i in notes if at(s) >= 0]
    beats_per_bar = grid.beats_per_bar or 4
    total_bars = math.ceil(max((e for _, e, _, _ in in_beats), default=0) / beats_per_bar)
    t = time.time()
    text, found, tracks = song_markdown(song, in_beats, grid, total_bars)
    steps["markdown"] = time.time() - t
    t = time.time()
    found["stems"] = separate(wav_for_stems, folder, tracks, found["tracks"])
    os.remove(wav_for_stems)
    steps["stems"] = time.time() - t

    base = os.path.join(folder, name)
    open(base + ".mid", "wb").write(mid)
    open(base + ".raw.mid", "wb").write(raw_mid)
    if musicxml:
        open(base + ".musicxml", "w").write(musicxml)
    if krn:
        open(base + ".krn", "w").write(krn)
    open(base + ".md", "w").write(text)
    grid_out = {"bpm": round(grid.bpm, 3), "beats_per_bar": grid.beats_per_bar,
                "first_downbeat": round(grid.first_downbeat, 3), "onset_delay": round(grid.onset_delay or 0, 4),
                "steady": grid.steady, "subdivision": grid.beat_subdivision,
                "beats": [round(float(b), 3) for b in grid.beats] if grid.beats is not None else None}
    with open(base + ".notes.json", "w") as f:
        json.dump({"audio": os.path.basename(audio), "grid": grid_out,
                   "notes": [[round(s, 3), round(e, 3), p, i] for s, e, p, i in notes]}, f)
    meta = {
        "build": BUILD, "commit": commit(), "date": datetime.datetime.now().isoformat(timespec="seconds"),
        "audio": {"file": os.path.basename(audio), "sha": sha(audio)},
        "input": {"file": os.path.basename(spec) if os.path.exists(spec) else None, "sha": sha(spec),
                  "given": song.given},
        "models": {"transcription": {"name": "MuScriptor", "size": MODEL, "dtype": DTYPE, "cfg": CFG},
                   "beats": "Beat This (via MuScriptor)", "stems": "HTDemucs 6s", "engraving": "MuseScore 4", "kern": "Verovio musicxml-hum"},
        "grid": {k: v for k, v in grid_out.items() if k != "beats"},
        "found": found,
        "notes": len(notes),
        "transcription_cached": cached,
        "missing": [f for f, ok in (("musicxml", musicxml), ("krn", krn)) if not ok],
        "seconds": {k: round(v, 1) for k, v in steps.items()},
    }
    with open(base + ".scribe.json", "w") as f:
        json.dump(meta, f, indent=2)
    print(f"{name}: {len(notes)} notes, {found['key']}, {found['tempo']} bpm in {beats_per_bar}, "
          f"{sum(steps.values()):.0f} s", flush=True)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--force", action="store_true")
    ap.add_argument("names", nargs="*")
    a = ap.parse_args()
    os.environ.setdefault("HF_HOME", os.path.expanduser("~/models/huggingface"))
    os.environ.setdefault("TORCH_HOME", os.path.expanduser("~/models/torch"))
    todo = {n: p for n, p in recordings(a.names).items()
            if a.force or a.names or not is_current(n, p, os.path.join(INPUT, n + ".md"))}
    if not todo:
        print("every output is current")
        sys.exit()
    from muscriptor import TranscriptionModel
    loaded = []

    def model():
        """The model, loaded on first use: a cached transcription needs it only for beats and MIDI."""
        if not loaded:
            loaded.append(TranscriptionModel.load_model(weights_path=MODEL, device="cuda", dtype=DTYPE))
        return loaded[0]
    for name, audio in todo.items():
        scribe(model, name, audio, os.path.join(INPUT, name + ".md"))
