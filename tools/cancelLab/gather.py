"""Serves the gather page at http://127.0.0.1:8767/cancelLab/gather.html, and keeps its takes in data/cancel/takes."""

import json
import re
import sys
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import butter, sosfiltfilt

TOOLS = Path(__file__).resolve().parents[1]
TAKES = TOOLS.parent / "data" / "cancel" / "takes"
PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8767
HOSTS = {f"127.0.0.1:{PORT}", f"localhost:{PORT}"}
TAKE_PATH = re.compile(r"/takes/([a-z0-9T-]+)/([a-z-]+\.(?:wav|json))", re.IGNORECASE)
MAX_BYTES = 200_000_000


def latency_of(output, mic, rate):
    """The frames from output to mic, and how far their match stands over the rest in dB."""
    band = butter(4, [1000, 8000], "band", fs=rate, output="sos")
    output, mic = sosfiltfilt(band, output), sosfiltfilt(band, mic)
    size = 2 * len(output)
    corr = np.abs(np.fft.irfft(np.fft.rfft(mic, size) * np.conj(np.fft.rfft(output, size)), size)[: int(0.6 * rate)])
    peak = int(np.argmax(corr))
    return peak, float(20 * np.log10(corr[peak] / (np.sqrt(np.mean(corr ** 2)) + 1e-12) + 1e-12))


class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(TOOLS), **kwargs)

    def translate_path(self, path):
        match = TAKE_PATH.fullmatch(path.split("?")[0])
        return str(TAKES / match[1] / match[2]) if match else super().translate_path(path)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store")
        super().end_headers()

    def answer(self, status, body):
        data = json.dumps(body).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        origin = self.headers.get("Origin", "").removeprefix("http://")
        length = int(self.headers.get("Content-Length", 0))
        if self.headers.get("Host") not in HOSTS or origin not in HOSTS or length > MAX_BYTES:
            return self.answer(403, "Refused")
        body = self.rfile.read(length)
        if self.path == "/latency":
            both = np.frombuffer(body, np.float32).astype(float)
            frames, prominence = latency_of(*np.split(both, 2), int(float(self.headers["X-Rate"])))
            return self.answer(200, {"frames": frames, "prominenceDb": prominence})
        match = TAKE_PATH.fullmatch(self.path)
        if not match:
            return self.answer(404, "No such path")
        folder = TAKES / match[1]
        folder.mkdir(parents=True, exist_ok=True)
        if match[2].endswith(".json"):
            (folder / match[2]).write_text(json.dumps(json.loads(body), indent=2))
        else:
            sf.write(folder / match[2], np.frombuffer(body, np.float32), int(float(self.headers["X-Rate"])), subtype="FLOAT")
        return self.answer(200, {"folder": str(folder.relative_to(TOOLS.parent))})

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    print(f"http://127.0.0.1:{PORT}/cancelLab/gather.html")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
