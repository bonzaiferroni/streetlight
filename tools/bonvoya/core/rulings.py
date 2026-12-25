"""The navigator's rulings on our wording, kept with the text they were about, to learn from in documents to come."""
import json
import os

from core import store


def keep(kind, title, **parts):
    """Adds one line to `rulings.jsonl`, which only grows."""
    with store.held(), open(os.path.join(store.DATA, "rulings.jsonl"), "a", encoding="utf-8") as file:
        file.write(json.dumps({"at": store.now(), "kind": kind, "title": title, **parts}, ensure_ascii=False) + "\n")


def keep_round(roll, flags):
    """Keeps the [flags] that made the newest version of [roll], with the text before and after."""
    if flags:
        before, after = roll["versions"][-2:]
        keep("flags", roll["name"], source=roll.get("source"), version=len(roll["versions"]) - 1, flags=flags, before=before, after=after)


def ruling(title, guidance, passage=None, after=None):
    """Keeps a ruling given in the terminal."""
    keep("said", title, passage=passage, guidance=guidance, after=after)
