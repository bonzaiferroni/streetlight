"""The server: the page and the labs, and what the page sends back."""
import contextlib
import functools
import http.server
import io
import json
import os
import subprocess
import sys
import threading
import time
import urllib.parse

import realm
from core import bounties, exchange, moonlog, speech, store
from core.store import ROOT, Astray

PORT = 8765
SERVED = ("tools", "logs", "data")
HOSTS = ("bonvoya.localhost", "127.0.0.1", "localhost")
REALM_FRESH_S = 60
# how often the charts are looked over for a change, and how long a page goes without a word
CHANGES_S = 0.2
STILL_HERE_S = 15
LONGEST_POST = 32000
# ten seconds of the page's audio: 16 kHz mono float32
LONGEST_AUDIO = 16000 * 4 * 10
# what the page may send, and who takes it
TAKERS = {"/replies": moonlog.reply, "/events": exchange.take, "/config": exchange.set_config}
VOICE_WORDS = ("hear", "open", "follow", "drop", "stop")

COMMAND = os.path.join(ROOT, "tools/bonvoya/bonvoya.py")
WATCH_S = 2


class Harbor(http.server.SimpleHTTPRequestHandler):
    """Serves the folders of [SERVED] under the repository root, without dotfiles."""
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map,
                      ".md": "text/plain; charset=utf-8", ".py": "text/plain; charset=utf-8"}

    # --- what is shown

    def do_GET(self):
        if self.path == "/changes":
            return self.send_changes()
        super().do_GET()

    def send_changes(self):
        """Names the charts to the page as events: all of them at first, then those that change, until it goes away."""
        self.send_response(200)
        self.send_header("Content-Type", "text/event-stream")
        self.end_headers()
        seen, quiet = {}, 0
        with contextlib.suppress(ConnectionError):
            while True:
                now = store.stamps()
                names = [name for name, stamp in now.items() if seen.get(name) != stamp]
                seen, quiet = now, 0 if names else quiet + CHANGES_S
                # a word now and then finds out whether the page is still there
                if names or quiet >= STILL_HERE_S:
                    self.wfile.write(f"data: {json.dumps(names)}\n\n".encode() if names else b": still here\n\n")
                    quiet = 0
                time.sleep(CHANGES_S)

    def send_head(self):
        path = urllib.parse.unquote(urllib.parse.urlparse(self.path).path)
        parts = [it for it in path.split("/") if it]
        if any(it.startswith(".") for it in parts):
            return self.send_error(404)
        match parts:
            case []:
                return self.redirect("/tools/bonvoya/")
            case ["labs", id]:
                return self.redirect(next((f"/{it['path']}" for it in store.load("fleet")["labs"] if it["id"] == id), None))
            case ["work", short]:
                return self.send_text(moonlog.work_of(short))
            case ["docs" | "logs", "bounty", *_, name] if name.endswith(".md"):
                return self.send_bounty(name)
            case ["logs", "bonvoya", "realm.js"]:
                refresh_realm()
                return super().send_head()
            # the bounties' pictures, and the site's icons
            case [("docs" | "logs"), "bounty", *_] | ["www", "icon", *_]:
                return super().send_head()
            case [folder, *_] if folder in SERVED:
                return super().send_head()
        return self.send_error(404)

    def send_bounty(self, name):
        """Sends a bounty from wherever it is kept, or as git last held it."""
        found = bounties.find(name)
        if found:
            self.path = "/" + urllib.parse.quote(found)
            return super().send_head()
        before = bounties.past(name)
        return self.send_text(before and before[1])

    def translate_path(self, path):
        """The file a path names, the charts coming from where they are kept."""
        served = super().translate_path(path)
        if store.DATA != store.CHARTS and served.startswith(store.CHARTS + os.sep):
            return os.path.join(store.DATA, os.path.relpath(served, store.CHARTS))
        return served

    # --- what is taken

    def do_POST(self):
        """Takes a word from the page itself. Another site's page is turned away: the agent acts on what is kept here."""
        host = self.headers.get("Host", "")
        if host not in (f"{name}:{self.server.server_port}" for name in HOSTS) or self.headers.get("Origin") != f"http://{host}":
            return self.send_error(403)
        url = urllib.parse.urlparse(self.path)
        try:
            if url.path.startswith("/voice/"):
                return self.pass_to_ear(url.path.removeprefix("/voice/"), urllib.parse.parse_qs(url.query).get("about", [""])[0])
            if self.headers.get_content_type() != "application/json":
                return self.send_error(403)
            if url.path not in TAKERS:
                return self.send_error(404)
            body = json.loads(self.read_body(LONGEST_POST))
            if not isinstance(body, dict):
                raise Astray("a word is an object")
            TAKERS[url.path](body)
        except (Astray, ValueError) as error:
            return self.send_error(400, str(error))
        self.send_response(204)
        self.end_headers()

    def read_body(self, longest):
        length = int(self.headers.get("Content-Length", 0))
        if not 0 <= length <= longest:
            raise Astray("too much at once")
        return self.rfile.read(length)

    def pass_to_ear(self, word, about):
        """Hands the page's audio, or a word of voice mode, to the ear, and keeps the turn it finishes as an event."""
        if word not in VOICE_WORDS:
            return self.send_error(404)
        state = speech.ask_ear(f"/{word}", self.read_body(LONGEST_AUDIO))
        if state is None:
            return self.send_error(503, "the ear is not running")
        if state.get("sent"):
            take_turn(state["sent"][:exchange.LONGEST], state.get("sentKind") == "greenlight", about)
        body = self.send_text(json.dumps(state), "application/json")
        self.wfile.write(body.read())

    # --- the answers

    def send_text(self, text, kind="text/plain; charset=utf-8"):
        """Answers with [text], or that there is none."""
        if text is None:
            return self.send_error(404)
        body = text.encode()
        self.send_response(200)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        return io.BytesIO(body)

    def redirect(self, location):
        if location is None:
            return self.send_error(404)
        self.send_response(302)
        self.send_header("Location", location)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def end_headers(self):
        # a chart may change twice in a second, closer than a browser can tell by its date
        is_chart = getattr(self, "path", "").startswith("/logs/bonvoya/")
        self.send_header("Cache-Control", "no-store" if is_chart else "no-cache")
        super().end_headers()

    def log_message(self, *args):
        pass


def take_turn(text, is_greenlight, about):
    """Keeps a spoken turn. A greenlight carries its words, a bare one none, and with nothing on deck it is only words."""
    if is_greenlight:
        try:
            return exchange.take({"kind": "greenlight", "about": about, "text": "" if text == "greenlight" else text})
        except Astray:
            pass
    exchange.take({"kind": "voice", "about": about, "text": text})


_realm_lock = threading.Lock()


def refresh_realm():
    """Draws the map again when it is older than [REALM_FRESH_S]. One that cannot be drawn leaves the last in place."""
    with _realm_lock:
        path = store.path_of("realm")
        if os.path.isfile(path) and time.time() - os.path.getmtime(path) < REALM_FRESH_S:
            return
        # a process of its own, as the drawing takes a while and would hold up every other answer
        drawn = subprocess.run([sys.executable, "-B", realm.__file__, "build"], capture_output=True, text=True)
        if drawn.returncode:
            print(f"the realm was not drawn: {drawn.stderr}", file=sys.stderr)


# --- the server, begun again when its code changes, so that it never serves by old code

def code_stamp():
    """The time of the last change to each file the server runs on."""
    folders = (os.path.dirname(COMMAND), os.path.dirname(os.path.abspath(__file__)))
    return {it.path: it.stat().st_mtime_ns for folder in folders for it in os.scandir(folder) if it.name.endswith(".py")}


def watch_code():
    """Begins the server again once its code has changed, come to rest, and runs."""
    running = seen = code_stamp()
    while True:
        time.sleep(WATCH_S)
        now = code_stamp()
        is_at_rest, seen = now == seen, now
        if now == running or not is_at_rest:
            continue
        tried = subprocess.run([sys.executable, "-B", COMMAND, "--help"], capture_output=True, text=True)
        if tried.returncode == 0:
            print("the code changed; serving afresh", flush=True)
            os.execv(sys.executable, sys.orig_argv)
        print(f"the code changed and does not run, so the old serves on: {tried.stderr}", file=sys.stderr, flush=True)
        running = now


def serve(port=PORT):
    try:
        server = http.server.ThreadingHTTPServer(("127.0.0.1", port), functools.partial(Harbor, directory=ROOT))
    except OSError:
        raise Astray(f"port {port} is taken; the harbor may already be open at http://bonvoya.localhost:{port}/")
    threading.Thread(target=watch_code, daemon=True).start()
    print(f"http://bonvoya.localhost:{port}/", flush=True)
    server.serve_forever()
