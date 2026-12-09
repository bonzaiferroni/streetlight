"""The section player: each song's arrangement laid on its recording, every section playable by its bars.

    python3 sections.py [port]      # then open http://localhost:8766
Serves sections.html, /songs.json (each output's sections, bar times and chords) and the files of input/ and output/
with Range support, so the audio seeks.
"""
import http.server
import json
import os
import re
import sys
import urllib.parse

HERE = os.path.dirname(os.path.abspath(__file__))
INPUT, OUTPUT = os.path.join(HERE, "input"), os.path.join(HERE, "output")
AUDIO = (".m4a", ".mp3", ".wav", ".flac", ".ogg", ".ogx", ".opus", ".aac")


def arrangement(md):
    """[(name, bars)] in play order, from the song file's Arrangement."""
    out, sizes, reading = [], {}, False
    for raw in md.splitlines():
        if raw.startswith("Arrangement:"):
            reading = True
            continue
        if reading and raw[:1].isspace() and raw.strip():
            name, _, bars = raw.strip().partition(":")
            name = name.strip()
            if bars.strip():
                sizes[name] = int(bars)
            out.append((name, sizes[name]))
        elif reading and raw.strip():
            break
    return out


def chord_measures(md):
    """{section name: [measure text]} from the song file's first chord track."""
    m = re.search(r"^## .+\(Chords\)\s*$(.*?)(?=^## |\Z)", md, re.M | re.S)
    out, name = {}, None
    for line in (m.group(1) if m else "").splitlines():
        line = line.strip()
        if line.endswith(":") and "|" not in line:
            name = line[:-1]
            out[name] = []
        elif line.startswith("|") and name:
            out[name] += [c.strip() for c in line.strip("|").split("|")]
    return out


def bar_times(grid, bars):
    """The start of each bar 0..[bars] in seconds of the recording: the tracked beats are the audio's own times, and
    the onset delay belongs to the transcribed notes, not to them."""
    per = grid["beats_per_bar"] or 4
    beats = grid.get("beats")
    if not beats:
        period = 60 / grid["bpm"]
        return [grid["first_downbeat"] + b * per * period for b in range(bars + 1)]
    zero = min(range(len(beats)), key=lambda i: abs(beats[i] - grid["first_downbeat"]))
    step = (beats[-1] - beats[0]) / (len(beats) - 1)
    out = []
    for b in range(bars + 1):
        i = zero + b * per
        t = beats[i] if 0 <= i < len(beats) else beats[-1] + (i - len(beats) + 1) * step
        out.append(t)
    return out


def songs():
    out = []
    for name in sorted(os.listdir(OUTPUT)) if os.path.isdir(OUTPUT) else []:
        base = os.path.join(OUTPUT, name, name)
        if not os.path.exists(base + ".md") or not os.path.exists(base + ".notes.json"):
            continue
        md = open(base + ".md").read()
        grid = json.load(open(base + ".notes.json"))["grid"]
        meta = json.load(open(base + ".scribe.json"))
        plays = arrangement(md)
        total = sum(b for _, b in plays)
        times = bar_times(grid, total)
        chords = chord_measures(md)
        sections, bar = [], 0
        for name_, bars in plays:
            sections.append({"name": name_, "first": bar, "bars": bars, "start": times[bar], "end": times[bar + bars],
                             "chords": chords.get(name_, [])})
            bar += bars
        stems_dir = os.path.join(OUTPUT, name, "stems")
        stems = sorted(f[:-4] for f in os.listdir(stems_dir) if f.endswith(".ogg")) if os.path.isdir(stems_dir) else []
        audio = next((f for f in os.listdir(INPUT) if os.path.splitext(f)[0] == name
                      and os.path.splitext(f)[1].lower() in AUDIO), None)
        title = md.splitlines()[0].lstrip("# ").strip()
        out.append({"name": name, "title": title, "audio": f"input/{audio}" if audio else None,
                    "stems": stems, "sections": sections, "bars": times,
                    "beatsPerBar": grid["beats_per_bar"] or 4, "bpm": grid["bpm"], "key": meta["found"]["key"]})
    return out


class Handler(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def send_bytes(self, body, kind):
        self.send_response(200)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        path = urllib.parse.unquote(urllib.parse.urlparse(self.path).path)
        if path in ("/", "/sections.html"):
            return self.send_bytes(open(os.path.join(HERE, "sections.html"), "rb").read(), "text/html; charset=utf-8")
        if path == "/songs.json":
            return self.send_bytes(json.dumps(songs()).encode(), "application/json")
        file = os.path.normpath(os.path.join(HERE, path.lstrip("/")))
        allowed = file.startswith(INPUT + os.sep) or file.startswith(OUTPUT + os.sep)
        if not allowed or not os.path.isfile(file):
            return self.send_error(404)
        self.send_ranged(file)

    def send_ranged(self, file):
        kinds = {".m4a": "audio/mp4", ".mp3": "audio/mpeg", ".wav": "audio/wav", ".flac": "audio/flac",
                 ".ogg": "audio/ogg", ".ogx": "audio/ogg", ".opus": "audio/ogg", ".aac": "audio/aac"}
        size = os.path.getsize(file)
        start, end = 0, size - 1
        m = re.match(r"bytes=(\d*)-(\d*)", self.headers.get("Range", ""))
        if m:
            if m.group(1):
                start = int(m.group(1))
                end = int(m.group(2)) if m.group(2) else end
            else:
                start = size - int(m.group(2))
            end = min(end, size - 1)
        self.send_response(206 if m else 200)
        self.send_header("Content-Type", kinds.get(os.path.splitext(file)[1].lower(), "application/octet-stream"))
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Content-Length", str(end - start + 1))
        if m:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.end_headers()
        with open(file, "rb") as f:
            f.seek(start)
            left = end - start + 1
            try:
                while left > 0:
                    chunk = f.read(min(left, 1 << 20))
                    self.wfile.write(chunk)
                    left -= len(chunk)
            except (BrokenPipeError, ConnectionResetError):
                pass


if __name__ == "__main__":
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8766
    print(f"section player on http://localhost:{port}")
    http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler).serve_forever()
