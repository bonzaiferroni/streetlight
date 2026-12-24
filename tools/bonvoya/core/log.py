"""The voyage log: where we have been, oldest first, each line under the voyage it was written on."""
import datetime

from core import store


def underway():
    """The id of the voyage underway, or `None`."""
    return next((it for it in store.load("fleet")["voyages"] if store.load(it)["status"] == "underway"), None)


def add(kind, text=None, bounties=None, voyage=None):
    """Adds a line of [text], or one that names [bounties], under [voyage] or the voyage underway."""
    line = {"at": datetime.datetime.now().isoformat(timespec="minutes"), "kind": kind, "text": text, "bounties": bounties, "voyage": voyage or underway()}
    with store.edit("log", []) as lines:
        lines.append({key: value for key, value in line.items() if value is not None})
