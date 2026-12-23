#!/usr/bin/env python3
"""The ear of bonvoya's voice mode: hears the navigator's microphone and hands each finished turn to bonvoya.

Runs on the voice venv, `data/voice/venv/bin/python tools/bonvoya/voice.py`, and answers bonvoya alone on
127.0.0.1:8766. The page sends 16 kHz mono float32 audio through bonvoya, which passes each finished turn on as an
event. A turn opens on the wake word, "Leadline", or at once inside the follow-up window after an exchange, and is
sent when it ends in "over".
"""
import glob
import http.server
import json
import os
import re
import sys
import threading
import time
import wave

import numpy as np

PORT = 8766
RATE = 16000
# the silence that ends an utterance, not a turn: a turn ends only in "over"
UTTERANCE_GAP = 0.9
# how long the wake word is not needed after an exchange
FOLLOW_UP = 25.0
# how much unspoken audio is kept while waiting for the wake word
IDLE_KEEP = 8.0
WAKE = re.compile(r"\b(lead|led)[\s-]*line\b[\s,.!?:;-]*", re.I)
OVER = re.compile(r"[\s,.!?-]*\bover\b[\s.!?]*$", re.I)
# ends a turn as "over" does and sends it as a greenlight, and needs no wake word
GREENLIGHT = re.compile(r"[\s,.!?-]*\bgreen[\s-]*light\b[\s.!?]*$", re.I)
# the recent utterances, each a wav beside its transcript, kept to try other models on
CACHE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../data/voice/turns")
CACHE_KEPT = 300
# the loudest 25 ms an utterance must reach to be heard: Whisper hears "Thank you." in a quiet breath or room tone,
# which peaked near 0.01 against 0.1 and more for the navigator's speech
QUIET_PEAK = 0.04


def load_cuda_libraries():
    """Puts the venv's CUDA libraries where CTranslate2 finds them."""
    venv = os.path.dirname(os.path.dirname(sys.executable))
    found = glob.glob(f"{venv}/lib/python3*/site-packages/nvidia/*/lib")
    if found and os.environ.get("LD_LIBRARY_PATH", "").split(":")[0] != found[0]:
        os.environ["LD_LIBRARY_PATH"] = ":".join(found + [os.environ.get("LD_LIBRARY_PATH", "")])
        os.execv(sys.executable, [sys.executable] + sys.argv)


# Whisper, loaded by main; the turn logic runs without it, as in the tests
model = None


class Ear:
    """The state of voice mode: the audio not yet heard out, the turn being spoken, and the follow-up window."""

    def __init__(self):
        self.lock = threading.Lock()
        self.audio = np.zeros(0, dtype=np.float32)
        self.turn = None  # the words of an open turn, or None while waiting for the wake word
        self.follow_until = 0.0
        self.heard = ""
        self.heard_at = 0.0
        self.sent_kind = "voice"

    def mode(self):
        if self.turn is not None:
            return "turn"
        return "follow" if time.time() < self.follow_until else "wake"

    def state(self, sent=None):
        kind = self.sent_kind if sent else None
        # live while the page is sending: a reply is then played by the page, not the Kokoro server
        is_live = time.time() - self.heard_at < 3
        return {"mode": self.mode(), "live": is_live, "heard": self.heard, "turn": " ".join(self.turn or []), "sent": sent, "sentKind": kind}

    def hear(self, samples):
        """Takes a chunk of audio, and returns the state with the turn it finished, if any."""
        with self.lock:
            self.heard_at = time.time()
            self.audio = np.concatenate([self.audio, samples])
            from faster_whisper.vad import VadOptions, get_speech_timestamps
            speech = get_speech_timestamps(self.audio, VadOptions(min_silence_duration_ms=300))
            if not speech:
                if self.turn is None:
                    self.audio = self.audio[-int(IDLE_KEEP * RATE):]
                return self.state()
            if (len(self.audio) - speech[-1]["end"]) / RATE < UTTERANCE_GAP:
                return self.state()
            # an utterance is finished: hear it, and drop it from the audio
            utterance = self.audio[max(0, speech[0]["start"] - RATE // 4):speech[-1]["end"] + RATE // 4]
            self.audio = self.audio[speech[-1]["end"]:]
            if loudness_peak(utterance) < QUIET_PEAK:
                return self.state()
            text = transcribe(utterance)
            keep_utterance(utterance, text)
            return self.state(self.take(text))

    def take(self, text):
        """Carries a heard utterance into the turn, and returns the turn when it ends in "over"."""
        self.heard = text
        if not text:
            return None
        green = GREENLIGHT.search(text)
        if green:
            words = " ".join((self.turn or []) + [WAKE.sub("", text[:green.start()]).strip()]).strip()
            self.turn, self.sent_kind = None, "greenlight"
            self.follow_until = time.time() + FOLLOW_UP
            # a greenlight with no words is sent all the same
            return words or "greenlight"
        self.sent_kind = "voice"
        if self.turn is None:
            wake = WAKE.search(text)
            if wake:
                text = text[wake.end():]
            elif self.mode() != "follow":
                return None
            self.turn = []
        ending = OVER.search(text)
        words = text[:ending.start()] if ending else text
        if words.strip():
            self.turn.append(words.strip())
        if not ending:
            return None
        sent, self.turn = " ".join(self.turn), None
        self.follow_until = time.time() + FOLLOW_UP
        return sent or None

    def follow(self):
        """Opens the follow-up window, as after a reply has been played."""
        with self.lock:
            self.follow_until = time.time() + FOLLOW_UP
            return self.state()

    def open(self):
        """Opens a turn, as the wake word does, when the navigator turns the mic on."""
        with self.lock:
            self.turn = self.turn if self.turn is not None else []
            return self.state()

    def drop(self):
        """Drops the open turn, as when the navigator sends it by hand, and opens the follow-up window."""
        with self.lock:
            self.turn, self.follow_until = None, time.time() + FOLLOW_UP
            return self.state()

    def stop(self):
        """Drops the audio and any open turn, as when voice mode is turned off."""
        with self.lock:
            self.audio = np.zeros(0, dtype=np.float32)
            self.turn, self.follow_until, self.heard_at = None, 0.0, 0.0
            return self.state()


def loudness_peak(samples):
    """The loudest 25 ms of [samples], as root mean square."""
    frames = samples[:len(samples) // 400 * 400].reshape(-1, 400)
    return float(np.sqrt((frames ** 2).mean(axis=1)).max()) if len(frames) else 0.0


def keep_utterance(samples, text):
    """Keeps [samples] and its transcript in [CACHE], dropping the oldest past [CACHE_KEPT]."""
    os.makedirs(CACHE, exist_ok=True)
    name = os.path.join(CACHE, time.strftime("%Y%m%d-%H%M%S"))
    with wave.open(f"{name}.wav", "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(RATE)
        file.writeframes((np.clip(samples, -1, 1) * 32767).astype(np.int16).tobytes())
    with open(f"{name}.txt", "w", encoding="utf-8") as file:
        file.write(text + "\n")
    for old in sorted(glob.glob(os.path.join(CACHE, "*.wav")))[:-CACHE_KEPT]:
        os.remove(old)
        if os.path.isfile(old[:-4] + ".txt"):
            os.remove(old[:-4] + ".txt")


def transcribe(samples):
    segments, _ = model.transcribe(samples, language="en", beam_size=5, initial_prompt="Ahoy, Leadline, matey. Aye, greenlight. Over.",
                                   condition_on_previous_text=False)
    # Whisper hears "Thank you." in a breath or a strum; a segment it doubts is speech is dropped
    heard = [it for it in segments if it.no_speech_prob < 0.5 and it.avg_logprob > -1.0]
    return " ".join(it.text.strip() for it in heard).strip()


ear = Ear()


class Port(http.server.BaseHTTPRequestHandler):
    """Answers bonvoya: `/hear` takes audio, `/open` opens a turn, `/follow` opens the window, `/drop` ends a turn, `/stop` clears,
    `/state` tells."""

    def do_GET(self):
        if self.path != "/state":
            return self.send_error(404)
        self.reply(ear.state())

    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(length) if length else b""
        if self.path == "/hear":
            return self.reply(ear.hear(np.frombuffer(body, dtype=np.float32)))
        if self.path == "/follow":
            return self.reply(ear.follow())
        if self.path == "/open":
            return self.reply(ear.open())
        if self.path == "/drop":
            return self.reply(ear.drop())
        if self.path == "/stop":
            return self.reply(ear.stop())
        self.send_error(404)

    def reply(self, state):
        body = json.dumps(state).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    load_cuda_libraries()
    from faster_whisper import WhisperModel
    model = WhisperModel("large-v3-turbo", device="cuda", compute_type="float16")
    print(f"listening on 127.0.0.1:{PORT}", flush=True)
    http.server.ThreadingHTTPServer(("127.0.0.1", PORT), Port).serve_forever()
