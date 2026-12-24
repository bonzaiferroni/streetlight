"""What the agent says aloud: through the page while voice mode is on, so its echo is cancelled, or else through Kokoro."""
import json
import os
import subprocess
import urllib.request
import uuid

from core import store

# the tests give a pipe and an ear of their own
VOICE = os.environ.get("KOKORO_PIPE") or "/tmp/kokoro-tts.fifo"
# the ear of voice mode, voice.py, and where the lines the page plays are written
EAR = os.environ.get("BONVOYA_EAR") or "http://127.0.0.1:8766"
SPOKEN_DIR = os.path.join(store.DATA, "voice")
SPOKEN_KEPT = 20


def ask_ear(path, body=None):
    """What the ear answers at [path], or `None` when it is not running."""
    try:
        request = urllib.request.Request(EAR + path, data=body, method="GET" if body is None else "POST")
        return json.loads(urllib.request.urlopen(request, timeout=30).read())
    except (OSError, ValueError):
        return None


def say_on_page(text, about=None):
    """Writes [text] as speech for the page to play, keeping the last [SPOKEN_KEPT] lines. A line [about] a level is a
    reply in its exchange."""
    os.makedirs(SPOKEN_DIR, exist_ok=True)
    draft = os.path.join(SPOKEN_DIR, f"{uuid.uuid4().hex}.wav")
    subprocess.run([os.path.join(store.ROOT, "tools/bonvoya/voiceSay.py"), text, draft], check=True)
    with store.edit("spoken", {"lines": []}) as spoken:
        seq = max((it["seq"] for it in spoken["lines"]), default=0) + 1
        os.replace(draft, os.path.join(SPOKEN_DIR, f"{seq}.wav"))
        lines = [*spoken["lines"], {"seq": seq, "at": store.now(), "text": text, "wav": f"{seq}.wav", "about": about}]
        spoken["lines"] = lines[-SPOKEN_KEPT:]
        for old in lines[:-SPOKEN_KEPT]:
            path = os.path.join(SPOKEN_DIR, old["wav"])
            if os.path.isfile(path):
                os.remove(path)


def say_aloud(text):
    """Says [text] through Kokoro, or in silence when it is not listening. Returns whether it was."""
    try:
        pipe = os.open(VOICE, os.O_WRONLY | os.O_NONBLOCK)
    except OSError:
        return False
    with os.fdopen(pipe, "w") as file:
        file.write(text + "\n")
    return True


def announce(text):
    """Says [text], when the navigator has the voice on."""
    if not store.load("config", {}).get("voice"):
        return
    if (ask_ear("/state") or {}).get("live"):
        say_on_page(text)
    else:
        say_aloud(text)
