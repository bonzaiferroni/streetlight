"""The ship's bell, rung at the workstation when the page wants the navigator, struck here from sine waves."""
import array
import math
import os
import subprocess
import wave

from core import store

# the tests give a player of their own
PLAYER = os.environ.get("BONVOYA_PLAYER") or "paplay"
RATE = 44100
# when each ring's strokes fall, in seconds: a pair to ask for a look, and eight bells to end a watch
RINGS = {"wanted": (0, 0.28), "watch": (0, 0.28, 0.95, 1.23, 1.9, 2.18, 2.85, 3.13)}
# the tones within one stroke, as (times the pitch, loudness, seconds to fade): the high ones go first, as in brass
PITCH = 830
TONES = ((0.5, 0.25, 0.9), (1, 1, 0.7), (1.19, 0.5, 0.5), (1.5, 0.3, 0.4), (2, 0.45, 0.3), (2.74, 0.25, 0.15), (3.76, 0.15, 0.08))
LOUDNESS = 0.3
TAIL = 2.0


def stroke():
    """One stroke of the bell, as samples from -1 to 1."""
    whole = sum(loudness for _, loudness, _ in TONES)
    return [min(1, at / 0.002) * sum(loudness * math.exp(-at / fade) * math.sin(math.tau * PITCH * times * at) for times, loudness, fade in TONES) / whole
            for at in (it / RATE for it in range(int(TAIL * RATE)))]


def wav_of(name):
    """The wav of the ring [name], struck the first time it is asked for."""
    path = os.path.join(store.DATA, "chimes", f"{name}.wav")
    if os.path.isfile(path):
        return path
    os.makedirs(os.path.dirname(path), exist_ok=True)
    struck, starts = stroke(), [int(it * RATE) for it in RINGS[name]]
    samples = [0.0] * (starts[-1] + len(struck))
    for start in starts:
        for at, sample in enumerate(struck):
            samples[start + at] += sample * LOUDNESS
    with wave.open(path + ".tmp", "wb") as file:
        file.setnchannels(1)
        file.setsampwidth(2)
        file.setframerate(RATE)
        file.writeframes(array.array("h", (int(max(-1, min(1, it)) * 32767) for it in samples)).tobytes())
    os.replace(path + ".tmp", path)
    return path


def play(name):
    """Plays the ring [name] and does not wait for it. A workstation without a player stays silent."""
    try:
        subprocess.Popen([PLAYER, wav_of(name)], stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
    except FileNotFoundError:
        pass


def ring(name):
    """Plays the ring [name], when the navigator has the bell on."""
    if store.load("config", {}).get("bell"):
        play(name)
