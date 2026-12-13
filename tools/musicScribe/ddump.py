"""Scribes the recording of a listener debug dump, as ground truth for what the listener read from it.

    venv/bin/python ddump.py <ddump zip>

Unpacks the zip into data/ddump/<stem>/, scribes its audio.ogg as input/<stem> with an input file held to the dump's
key, meter and tempo and to the voice, bar 1 set at the listener's first recorded measure, and copies the MIDI and
notes beside listen.json.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
NAMES = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]


def spec_of(dump):
    """The input file of the dump: its Kotlin key and meter read back from their printed form."""
    tonic = int(re.search(r"Chroma\(value=(\d+)\)", dump["key"]).group(1))
    mode = re.search(r"mode=(\w+)", dump["key"]).group(1)
    beats, unit = re.search(r"beats=(\d+), beatUnit=(\d+)", dump["time"]).groups()
    return "\n".join([
        "# Listener dump", "",
        f"Key: {NAMES[tonic]} {mode}",
        f"Time: {beats}/{unit}",
        f"Tempo: {dump['bpm']}",
        f"Downbeat: {dump['startSeconds']:.3f}",
        "", "## Voice (Melody)", "-instruments: voice", "",
    ])


def main(path):
    stem = os.path.splitext(os.path.basename(path))[0]
    folder = os.path.join(os.path.dirname(os.path.abspath(path)), stem)
    with zipfile.ZipFile(path) as z:
        z.extractall(folder)
    dump = json.load(open(os.path.join(folder, "listen.json")))
    shutil.copy(os.path.join(folder, "audio.ogg"), os.path.join(HERE, "input", stem + ".ogg"))
    with open(os.path.join(HERE, "input", stem + ".md"), "w") as f:
        f.write(spec_of(dump))
    subprocess.run([sys.executable, os.path.join(HERE, "scribe.py"), "--force", stem], check=True)
    out = os.path.join(HERE, "output", stem)
    for suffix in (".mid", ".notes.json", ".md"):
        shutil.copy(os.path.join(out, stem + suffix), os.path.join(folder, "scribe" + suffix))
    print(folder)


if __name__ == "__main__":
    main(sys.argv[1])
