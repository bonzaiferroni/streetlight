#!/usr/bin/env python3
"""Serves the mix lab's page and runs its studio. See README.md."""
import argparse
import asyncio
import http.server
import io
import json
import os
import re
import threading
import time
import wave as wave_file

import numpy as np

from audio_mic import AudioMic
from mix_session import ClipLibrary, MixSession
from music import Mix, MixNotation, demo_music
from music_player import MusicPlayer
from sound_card import PipeWireCard, SimulatedCard, SimulatedMusician
from studio_audio import StudioAudio
from tap import Messenger, Store

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.normpath(os.path.join(HERE, "../../.."))
FILES = {"/": "view/index.html", "/mix.css": "view/mix.css", "/mix.js": "view/mix.js",
         "/lab.css": "../../webLab/lab.css"}
TYPES = {".html": "text/html", ".css": "text/css", ".js": "text/javascript", ".svg": "image/svg+xml"}
TICK_SECONDS = 0.04


class Lab:
    """The studio behind the page: one mix, its session, and a mic that records freely."""

    def __init__(self, card):
        self.source = demo_music()
        is_simulated = isinstance(card, SimulatedCard)
        self.audio = StudioAudio(card, card.latency_frames / card.sample_rate if is_simulated else None)
        self.player = MusicPlayer(self.audio)
        if is_simulated:
            card.musician = SimulatedMusician(self.player, self.source)
            card.musician.audio = self.audio
        self.messenger, self.library = Messenger(), ClipLibrary()
        self.is_click_on_state = Store(True)
        self.mix = Mix("mix", "Lab mix", (MixNotation("bass-a", keeps_time=True), MixNotation("chords-a")))
        self.session = MixSession(self.mix, self.source, self.player, self.is_click_on_state, self.audio, self.library, self.messenger)
        self.free_mic = AudioMic(self.audio, self.player, self.messenger)
        self.mics = {"mix": self.session.mic, "free": self.free_mic}

    def act(self, name, args):
        session = self.session
        other = {"mix": self.free_mic, "free": session.mic}
        mic = self.mics.get(args.get("mic"))
        if name in ("record", "play") and mic:
            # both mics play on one player, and the other's recording is left alone
            if other[args["mic"]].phase_state.now == "Playing":
                other[args["mic"]].stop()
        actions = {
            "record": lambda: mic.record(),
            "play": lambda: mic.play(max(float(args.get("seconds", 0)), 0)),
            "stop": lambda: mic.stop(),
            "click": lambda: self.is_click_on_state.set(not self.is_click_on_state.now),
            "calibrate": lambda: asyncio.create_task(session.calibrate()),
            "save": session.save_wave,
            "playClip": lambda: session.play_clip(args["clipId"]),
            "removeClip": lambda: session.remove_clip(args["clipId"]),
        }
        actions[name]()

    def mic_view(self, mic, peaks_from):
        wave, peaks = mic.wave_state.now, mic.live_peaks()
        return {
            "phase": mic.phase_state.now,
            "waveId": id(wave) if wave else None,
            "seconds": peaks.duration_seconds if peaks else wave.duration_seconds if wave else 0,
            "playhead": mic.playhead_seconds(),
            "peaksFrom": peaks_from,
            "peaks": peaks.values[peaks_from:] if peaks else [],
            "chunkSeconds": 128 / self.audio.sample_rate,
        }

    def view(self, peaks_from):
        session = self.session
        return {
            "mics": {name: self.mic_view(mic, peaks_from[name]) for name, mic in self.mics.items()},
            "isClickOn": self.is_click_on_state.now,
            "isCalibrated": self.audio.is_calibrated_state.now,
            "isCalibrating": self.audio.is_calibrating_state.now,
            "stage": session.stage_label(),
            "playhead": session.playhead_state.now,
            "clipId": session.clip_id_state.now,
            "clips": [{"clipId": it.clip_id, "label": it.label_text, "detail": f"{it.bpm} bpm · {it.meter} · {it.sounding_key}"} for it in session.clips],
            "messages": self.messenger.messages[-3:],
            "messageCount": len(self.messenger.messages),
        }

    def timeline_view(self):
        timeline = self.session.timeline
        return {
            "endTick": timeline.end_tick, "performanceTick": timeline.performance_tick,
            "captures": [{"windowTick": it.window_tick, "trackType": self.source.track_of(it.track_id).track_type} for it in timeline.captures],
        }


def wav_of(wave):
    file = io.BytesIO()
    with wave_file.open(file, "wb") as out:
        out.setnchannels(1)
        out.setsampwidth(2)
        out.setframerate(wave.sample_rate)
        out.writeframes((np.clip(wave.samples, -1, 1) * 32767).astype("<i2").tobytes())
    return file.getvalue()


def handler_of(lab, loop):
    async def call(run):
        return run()

    def on_loop(run):
        """The result of [run] on the studio's own thread."""
        return asyncio.run_coroutine_threadsafe(call(run), loop).result(5)

    class Handler(http.server.BaseHTTPRequestHandler):
        def do_GET(self):
            path, _, query = self.path.partition("?")
            icon = re.fullmatch(r"/icon/([a-z-]+\.svg)", path)
            peaks = re.fullmatch(r"/peaks/(mix|free)", path)
            audio = re.fullmatch(r"/wave/(mix|free)\.wav", path)
            if path in FILES or icon:
                file = os.path.join(HERE, FILES[path]) if path in FILES else os.path.join(ROOT, "www/icon", icon[1])
                if not os.path.isfile(file):
                    return self.send_error(404)
                return self.reply(open(file, "rb").read(), TYPES[os.path.splitext(file)[1]])
            if path == "/timeline":
                return self.reply(json.dumps(on_loop(lab.timeline_view)).encode(), "application/json")
            if path == "/events":
                return self.stream()
            wave = lab.mics[(peaks or audio)[1]].wave_state.now if peaks or audio else None
            if wave is None:
                return self.send_error(404)
            if audio:
                return self.reply(wav_of(wave), "audio/wav")
            return self.reply(json.dumps(wave.read_peaks(1200)).encode(), "application/json")

        def do_POST(self):
            # only the lab's own page may work the mic
            host = self.headers.get("Host", "")
            port = self.server.server_port
            if host not in (f"127.0.0.1:{port}", f"localhost:{port}") or self.headers.get("Origin") != f"http://{host}":
                return self.send_error(403)
            try:
                body = json.loads(self.rfile.read(min(int(self.headers.get("Content-Length", 0)), 10_000)))
                on_loop(lambda: lab.act(body["name"], body.get("args", {})))
            except (KeyError, ValueError, AttributeError, TypeError) as error:
                return self.send_error(400, type(error).__name__)
            self.send_response(204)
            self.end_headers()

        def stream(self):
            """Sends the state whenever it changes, each mic's live peaks only once."""
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream")
            self.end_headers()
            sent = {name: 0 for name in lab.mics}
            last = None
            try:
                while True:
                    view = on_loop(lambda: lab.view(sent))
                    for name, it in view["mics"].items():
                        sent[name] = it["peaksFrom"] + len(it["peaks"]) if it["phase"] == "Recording" else 0
                    if view != last:
                        self.wfile.write(f"data: {json.dumps(view)}\n\n".encode())
                        self.wfile.flush()
                    last = view
                    time.sleep(TICK_SECONDS)
            except (BrokenPipeError, ConnectionResetError):
                pass

        def reply(self, body, type):
            self.send_response(200)
            self.send_header("Content-Type", type)
            self.send_header("Content-Length", str(len(body)))
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(body)

        def log_message(self, *args):
            pass

    return Handler


async def main():
    parser = argparse.ArgumentParser(description="Serves the mix lab.")
    parser.add_argument("--mic", action="store_true", help="use this computer's mic and speakers instead of the simulated room")
    parser.add_argument("--speed", type=float, default=1, help="how many times faster than real time the simulated room runs")
    parser.add_argument("--port", type=int, default=8768)
    args = parser.parse_args()
    lab = Lab(PipeWireCard() if args.mic else SimulatedCard(speed=args.speed, bleed=0.05))
    server = http.server.ThreadingHTTPServer(("127.0.0.1", args.port), handler_of(lab, asyncio.get_running_loop()))
    server.daemon_threads = True
    threading.Thread(target=server.serve_forever, daemon=True).start()
    print(f"http://127.0.0.1:{args.port}/", flush=True)
    await lab.audio.run()


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        pass
