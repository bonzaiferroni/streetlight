"""The charts on disk: each a data file the page reads as a script, holding one object."""
import contextlib
import copy
import datetime
import fcntl
import json
import os
import re
import threading

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../.."))
CHARTS = os.path.join(ROOT, "logs/bonvoya")
DATA = os.environ.get("BONVOYA_DATA") or CHARTS
# the files that are not a voyage, each with the call it makes on the page, whose window has a focus() of its own
CALLS = {"fleet": "fleet", "log": "log", "focus": "onDeck", "events": "events", "heard": "heard", "config": "config",
         "spoken": "spoken", "realm": "realm"}
MOON_CALLS = {"moon-": "moon", "replies-": "replies"}


class Astray(Exception):
    """What was asked cannot be done, and why, in words for whoever asked."""


def path_of(name):
    return os.path.join(DATA, f"{name}.js")


def exists(name):
    return os.path.isfile(path_of(name))


def stamps():
    """The time of the last change to each chart, by its name. The realm is left out, as the page asks for it itself."""
    return {it.name[:-3]: it.stat().st_mtime_ns for it in os.scandir(DATA) if it.name.endswith(".js") and it.name != "realm.js"}


def is_free(name):
    """Whether a new voyage may be called [name]."""
    return bool(re.fullmatch(r"[a-z0-9-]+", name)) and name not in CALLS and not name.startswith(tuple(MOON_CALLS)) and not exists(name)


def load(name, default=None):
    """The object a data file hands to its call, as `voyage({...});`, or a copy of [default] when there is no such file."""
    if not exists(name):
        if default is None:
            raise Astray(f"no such chart: {name}")
        return copy.deepcopy(default)
    with open(path_of(name), encoding="utf-8") as file:
        text = file.read()
    return json.loads(text[text.index("(") + 1:text.rindex(")")])


def save(name, value):
    call = CALLS.get(name) or next((call for start, call in MOON_CALLS.items() if name.startswith(start)), "voyage")
    draft = path_of(name) + ".tmp"
    with open(draft, "w", encoding="utf-8") as file:
        file.write(f"{call}({json.dumps(value, indent=2, ensure_ascii=False)});\n")
    os.replace(draft, path_of(name))


# one lock for every chart, so that a change to several is seen whole, by the server's threads and other commands alike
_lock = threading.RLock()
_open = set()
_depth = 0


@contextlib.contextmanager
def held():
    """Keeps every other writer of the charts waiting. Not for work that takes its time, such as speech."""
    global _depth
    with _lock, open(os.path.join(DATA, ".lock"), "w") as file:
        if _depth == 0:
            fcntl.flock(file, fcntl.LOCK_EX)
        _depth += 1
        try:
            yield
        finally:
            _depth -= 1


@contextlib.contextmanager
def edit(name, default=None):
    """Gives the chart [name] to be changed, and saves it after, unless the change is given up with an exception."""
    with held():
        # the outer edit would save over the inner one
        assert name not in _open, f"{name} is being edited already"
        _open.add(name)
        try:
            value = load(name, default)
            yield value
            save(name, value)
        finally:
            _open.discard(name)


def now():
    return datetime.datetime.now().isoformat(timespec="seconds")


def today():
    return datetime.date.today().isoformat()
