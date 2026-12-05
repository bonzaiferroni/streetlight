"""SALAMI (Smith et al. 2011) Internet Archive subset: live recordings from archive.org with section annotations by
two annotators. Annotations from github.com/DDMAL/salami-data-public; audio fetched by track stem through the
archive.org metadata API, since the indexed *_vbr.mp3 names have since been renamed."""

import csv
import json
import os
import subprocess
import sys
import urllib.request
from concurrent.futures import ThreadPoolExecutor

import numpy as np

DATA = os.environ.get("SALAMI_DATA", os.path.join(os.path.dirname(__file__), "../../data/listen/salami"))
REPO = os.path.join(DATA, "salami-data-public-master")
AUDIO = os.path.join(DATA, "audio")
RATE = 22050


def index():
    with open(os.path.join(REPO, "metadata", "id_index_internetarchive.csv")) as f:
        return list(csv.DictReader(f))


def fetch(row):
    out = os.path.join(AUDIO, row["SONG_ID"] + ".mp3")
    if os.path.exists(out):
        return row["SONG_ID"], "cached"
    parts = row["URL"].split("/download/")[1].split("/")
    identifier, name = parts[0], parts[-1]
    stem = name.replace("_vbr.mp3", "")
    try:
        with urllib.request.urlopen(f"https://archive.org/metadata/{identifier}", timeout=30) as r:
            files = json.load(r)["files"]
        match = [f["name"] for f in files if f["name"] in (stem + ".mp3", stem + "_vbr.mp3")]
        if not match:
            return row["SONG_ID"], "missing"
        url = f"https://archive.org/download/{identifier}/{match[0]}"
        urllib.request.urlretrieve(url, out + ".part")
        os.rename(out + ".part", out)
        return row["SONG_ID"], "ok"
    except Exception as e:  # noqa: BLE001 - a lab fetch reports and moves on
        return row["SONG_ID"], f"error {e}"


def sections(song_id, annotator=1):
    """(start seconds, function label) of each section by annotator 1 or 2, or None when absent."""
    path = os.path.join(REPO, "annotations", song_id, "parsed", f"textfile{annotator}_functions.txt")
    if not os.path.exists(path):
        return None
    rows = []
    with open(path) as f:
        for line in f:
            t, _, label = line.strip().partition("\t")
            rows.append((float(t), label))
    return rows


def uppercase(song_id, annotator=1):
    """(start seconds, letter label) at the large scale, A, B, A'... or None when absent."""
    path = os.path.join(REPO, "annotations", song_id, "parsed", f"textfile{annotator}_uppercase.txt")
    if not os.path.exists(path):
        return None
    with open(path) as f:
        return [(float(t), label) for t, _, label in (line.strip().partition("\t") for line in f)]


def audio(song_id):
    raw = subprocess.run(["ffmpeg", "-v", "quiet", "-i", os.path.join(AUDIO, song_id + ".mp3"), "-ac", "1", "-ar",
                          str(RATE), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype=np.float32)


def available():
    return sorted(f[:-4] for f in os.listdir(AUDIO) if f.endswith(".mp3"))


if __name__ == "__main__":
    os.makedirs(AUDIO, exist_ok=True)
    count = int(sys.argv[1]) if len(sys.argv) > 1 else 150
    rows = [r for r in index() if sections(r["SONG_ID"]) is not None][:count]
    with ThreadPoolExecutor(6) as pool:
        for song, status in pool.map(fetch, rows):
            if status != "ok":
                print(song, status, flush=True)
    print("done", len(available()), flush=True)
