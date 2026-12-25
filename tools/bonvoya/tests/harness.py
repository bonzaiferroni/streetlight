"""A throwaway repository with bonvoya aboard, for tests that run its commands as the agent does and its server as the
page does. Nothing of the real repository is touched."""
import contextlib
import json
import os
import shutil
import socket
import subprocess
import sys
import tempfile
import time
import unittest
import urllib.error
import urllib.request

BONVOYA = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
# a realm of one region, so that the map is drawn in a moment
REALMS = {"realms": [{"id": "python", "name": "Pythonia", "at": [0, 0], "suffix": ".py", "charts": [{"id": "python", "file": "tools/python.realm.json", "root": "tools"}]}],
          "routes": [{"id": "koala", "name": "Koala", "stops": ["python:realm", "python:moon"]}]}
REGION = {"at": [0, 0], "regions": {"tools/bonvoya": {"at": [0, 0], "size": 1.3, "terrain": "harbor", "lore": "Home."}}}


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as file:
        file.write(text)


class Ship(unittest.TestCase):
    """A test aboard a repository of its own, with a `server` nested in it, two voyages charted and the first underway."""

    def setUp(self):
        self.root = tempfile.mkdtemp(prefix="bonvoya-test-")
        self.addCleanup(shutil.rmtree, self.root, ignore_errors=True)
        # a home of its own keeps the tests from the sessions and the git settings of the real one
        self.env = {**os.environ, "HOME": self.root, "PYTHONDONTWRITEBYTECODE": "1", "GIT_CONFIG_NOSYSTEM": "1",
                    **{f"GIT_{role}_{part}": value for role in ("AUTHOR", "COMMITTER") for part, value in (("NAME", "Tester"), ("EMAIL", "tester@example.com"))}}
        self.env.pop("BONVOYA_DATA", None)
        # nothing is said aloud, and the real ear is left alone
        self.env.update(KOKORO_PIPE=self.path("kokoro"), BONVOYA_EAR="http://127.0.0.1:9", BONVOYA_PLAYER=self.path("player"))
        shutil.copytree(BONVOYA, self.path("tools/bonvoya"), ignore=shutil.ignore_patterns("tests", "__pycache__"))
        write(self.path("tools/bonvoya/realms.json"), json.dumps(REALMS))
        write(self.path("tools/python.realm.json"), json.dumps(REGION))
        write(self.path(".gitignore"), "/logs/\n/www/\n/server/\n/.claude/\nwhisper/\n")
        write(self.path("docs/bounty/first-voyage/foo.md"), "# Foo\n")
        write(self.path("docs/bounty/bar.md"), "# Bar\n")
        write(self.path("docs/bounty/whisper/hole.md"), "# Hole\n")
        # the icons the map and the page draw with
        os.makedirs(self.path("www"))
        os.symlink(os.path.join(BONVOYA, "../../www/icon"), self.path("www/icon"))
        write(self.path("notes.txt"), "one\n")
        write(self.path("server/notes.txt"), "one\n")
        for repo in (".", "server"):
            self.git("init", "-q", "-b", "main", repo=repo)
            self.commit("begun", repo=repo)
        self.chart("fleet", {"site": "http://localhost:8080", "voyages": ["first", "second"], "labs": [], "moons": []})
        self.chart("first", {"id": "first", "name": "First voyage", "status": "underway", "gist": "The first.", "legs": [
            {"name": "Morning", "items": [{"name": "Foo fix", "gist": "Foo is broken.", "status": "open", "doc": "docs/bounty/foo.md"},
                                          {"name": "Bar fix", "gist": "Bar is too.", "status": "open"}]},
            {"name": "Evening", "items": [{"name": "Hole", "gist": "A hole.", "status": "open", "doc": "docs/bounty/hole.md"}]}]})
        self.chart("second", {"id": "second", "name": "Second voyage", "status": "planned", "gist": "The second.", "legs": []})

    def path(self, name):
        return os.path.join(self.root, name)

    def exists(self, name):
        return os.path.isfile(self.path(name))

    def read(self, name):
        with open(self.path(name), encoding="utf-8") as file:
            return file.read()

    # --- the charts, as the page reads them

    def chart(self, name, value):
        write(self.path(f"logs/bonvoya/{name}.js"), f"{'fleet' if name == 'fleet' else 'voyage'}({json.dumps(value)});\n")

    def data(self, name):
        text = self.read(f"logs/bonvoya/{name}.js")
        return json.loads(text[text.index("(") + 1:text.rindex(")")])

    def items(self, voyage):
        return {item["name"]: item for leg in self.data(voyage)["legs"] for item in leg["items"]}

    def stack(self):
        return self.data("focus")["stack"]

    def logged(self):
        return [(it["kind"], it.get("text") or ", ".join(it.get("bounties", []))) for it in self.data("log")]

    # --- git

    def git(self, *args, repo="."):
        return subprocess.run(["git", "-C", self.path(repo), *args], env=self.env, check=True, capture_output=True, text=True).stdout

    def commit(self, message, repo="."):
        self.git("add", "-A", repo=repo)
        self.git("commit", "-q", "-m", message, repo=repo)

    def stash(self, name, repo=".", text="two\n"):
        write(self.path(f"{repo}/notes.txt"), text)
        self.git("stash", "push", "-q", "-m", f"moon: {name}", repo=repo)

    # --- the commands

    def start(self, script, *args):
        return subprocess.Popen([sys.executable, self.path(f"tools/bonvoya/{script}.py"), *args], env=self.env, cwd=self.root,
                                stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)

    def run_script(self, script, *args):
        process = self.start(script, *args)
        out, err = process.communicate(timeout=60)
        return process.returncode, out, err

    def bonvoya(self, *args):
        """What the command prints, which must succeed."""
        code, out, err = self.run_script("bonvoya", *args)
        self.assertEqual(0, code, f"bonvoya {' '.join(args)}: {err}")
        return out

    def moon(self, *args):
        code, out, err = self.run_script("moon", *args)
        self.assertEqual(0, code, f"moon {' '.join(args)}: {err}")
        return out

    def python(self, code):
        """Runs [code] beside bonvoya's modules."""
        subprocess.run([sys.executable, "-c", code], env=self.env, cwd=self.path("tools/bonvoya"), check=True, timeout=60)

    def refused(self, *args, script="bonvoya"):
        """Why the command was refused, which must be a sentence and not a trace."""
        code, _, err = self.run_script(script, *args)
        self.assertNotEqual(0, code, f"{script} {' '.join(args)} should be refused")
        self.assertNotIn("Traceback", err)
        return err

    # --- the server

    @contextlib.contextmanager
    def harbor(self):
        """Serves the page for the length of the test, and gives a way to call on it."""
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        process = self.start("bonvoya", "serve", "--port", str(port))
        try:
            harbor = Harbor(port)
            for _ in range(100):
                with contextlib.suppress(OSError):
                    socket.create_connection(("127.0.0.1", port), 0.2).close()
                    break
                time.sleep(0.05)
            yield harbor
        finally:
            process.terminate()
            process.communicate()


class Harbor:
    def __init__(self, port):
        self.home = f"http://127.0.0.1:{port}"

    def get(self, path):
        """The status and text of a page."""
        return self.call(urllib.request.Request(self.home + path))

    def post(self, path, body, origin=None):
        headers = {"Content-Type": "application/json", "Origin": origin or self.home}
        return self.call(urllib.request.Request(self.home + path, data=json.dumps(body).encode(), headers=headers, method="POST"))[0]

    @staticmethod
    def call(request):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                return response.status, response.read().decode()
        except urllib.error.HTTPError as error:
            return error.code, ""
