"""The model review page: every truth lane of a song as a piano roll over its audio.

    python review.py [port]      # then open http://localhost:8765
Serves review.html, /index.json (songs, their lanes, stems and reference sections), and data/listen files
with Range support so the audio seeks.
"""
import http.server
import json
import os
import re
import sys
import urllib.parse

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "../../../data/listen"))
TRUTH, WAV, STEMS6, REFS = (os.path.join(ROOT, d) for d in ("truth", "wav", "stems6", "refs"))


def slug(stem):
    name = stem.rsplit(".", 1)[0]
    name = re.sub(r"^The Shins - ", "", name)
    return re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-")


def reference(stem):
    path = os.path.join(REFS, slug(stem) + ".truth.json")
    if not os.path.exists(path):
        return None
    t = json.load(open(path))
    side = "capture" if stem.endswith(".capture") else "official"
    sections = [{"name": s["name"], "start": s[side], "bars": s.get("bars")} for s in t.get("sections", [])]
    return {"bpm": t["bpm"], "meter": 4, "sections": sections}


def index():
    songs = {}
    for model in sorted(os.listdir(TRUTH)) if os.path.isdir(TRUTH) else []:
        folder = os.path.join(TRUTH, model)
        if not os.path.isdir(folder) or model.startswith("v0"):
            continue
        for f in sorted(os.listdir(folder)):
            if f.endswith(".json"):
                songs.setdefault(f[:-5], []).append(model)
    order = ["muscriptor", "muscriptor-stems", "yourmt3", "adtof", "basicpitch-bass"]
    rank = lambda m: (order.index(m) if m in order else len(order), m)
    out = []
    for stem in sorted(set(songs) | {f[:-4] for f in os.listdir(WAV) if f.endswith(".wav")}):
        stems = []
        if os.path.isdir(os.path.join(STEMS6, stem)):
            stems = sorted(f[:-4] for f in os.listdir(os.path.join(STEMS6, stem)) if f.endswith(".wav"))
        out.append({"stem": stem, "audio": f"wav/{stem}.wav", "stems": stems,
                    "lanes": sorted(songs.get(stem, []), key=rank), "reference": reference(stem)})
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
        if path in ("/", "/review.html"):
            return self.send_bytes(open(os.path.join(HERE, "review.html"), "rb").read(), "text/html; charset=utf-8")
        if path == "/index.json":
            return self.send_bytes(json.dumps(index()).encode(), "application/json")
        file = os.path.normpath(os.path.join(ROOT, path.lstrip("/")))
        if not file.startswith(ROOT + os.sep) or not os.path.isfile(file):
            return self.send_error(404)
        if file.endswith(".json"):
            return self.send_bytes(open(file, "rb").read(), "application/json")
        self.send_ranged(file)

    def send_ranged(self, file):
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
        self.send_header("Content-Type", "audio/wav" if file.endswith(".wav") else "application/octet-stream")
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
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8765
    print(f"review page on http://localhost:{port}")
    http.server.ThreadingHTTPServer(("127.0.0.1", port), Handler).serve_forever()
