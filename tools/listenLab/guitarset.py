"""GuitarSet (Xi et al. 2018, CC BY 4.0) from the taohu/guitarset Hugging Face mirror: mono mic audio and labels,
decoded once into a cache of .npy files and a labels.json."""

import io
import json
import os
import sys

import numpy as np

DATA = os.environ.get("LISTEN_DATA", os.path.join(os.path.dirname(__file__), "../../data/listen/guitarset"))
CACHE = os.path.join(DATA, "cache")
PITCH = {"C": 0, "C#": 1, "Db": 1, "D": 2, "D#": 3, "Eb": 3, "E": 4, "F": 5, "F#": 6, "Gb": 6, "G": 7, "G#": 8,
         "Ab": 8, "A": 9, "A#": 10, "Bb": 10, "B": 11}


def build_cache():
    import pyarrow.parquet as pq
    import soundfile as sf
    os.makedirs(CACHE, exist_ok=True)
    labels = {}
    for name in sorted(os.listdir(DATA)):
        if not name.endswith(".parquet"):
            continue
        # the mirror's columns are shifted: "style" holds the genre and "mode" holds comp or solo
        table = pq.read_table(os.path.join(DATA, name), columns=["track_id", "style", "tempo", "key_mode", "mode",
                                                                  "jams", "audio_mic"])
        for row in table.to_pylist():
            track = row["track_id"]
            path = os.path.join(CACHE, track + ".npy")
            if not os.path.exists(path):
                samples, rate = sf.read(io.BytesIO(row["audio_mic"]["bytes"]), dtype="float32")
                if samples.ndim > 1:
                    samples = samples.mean(axis=1)
                np.save(path, samples)
            annotations = json.loads(row["jams"])["annotations"]
            jams = {a["namespace"]: a["data"] for a in annotations}
            # two chord annotations: the lead sheet first, then the voicings transcribed from the played notes
            chord_sets = [a["data"] for a in annotations if a["namespace"] == "chord"]
            beats = [dict(time=d["time"], position=d["value"]["position"], num_beats=d["value"]["num_beats"])
                     for d in jams["beat_position"]]
            sheet, played = ([dict(time=d["time"], duration=d["duration"], value=d["value"]) for d in data]
                             for data in chord_sets)
            # one note_midi annotation per string; midi is continuous (bends and tuning kept)
            notes = sorted((dict(time=d["time"], duration=d["duration"], midi=d["value"], string=i)
                            for i, data in enumerate(a["data"] for a in annotations if a["namespace"] == "note_midi")
                            for d in data), key=lambda n: n["time"])
            key, mode = row["key_mode"].split(":")
            labels[track] = dict(genre=row["style"], style=row["mode"], tempo=float(row["tempo"]), key=key,
                                 mode=mode, beats=beats, chords=played, sheet_chords=sheet, notes=notes,
                                 rate=44100)
        print(name, len(labels), file=sys.stderr)
    with open(os.path.join(DATA, "labels.json"), "w") as f:
        json.dump(labels, f)


def tracks():
    """(track id, label dict) for each track, the label's key_index set as tonic * 2 + minor."""
    with open(os.path.join(DATA, "labels.json")) as f:
        labels = json.load(f)
    for track, label in sorted(labels.items()):
        label["key_index"] = PITCH[label["key"]] * 2 + (1 if label["mode"].startswith("min") else 0)
        yield track, label


def audio(track):
    return np.load(os.path.join(CACHE, track + ".npy"))


if __name__ == "__main__":
    build_cache()
