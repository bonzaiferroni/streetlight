"""The Moon Log: the record of a moon voyage, which the agent writes, and the navigator's replies to it, which the server
writes as they come in from the page."""
import contextlib
import datetime
import glob
import json
import os

from core import bounties, chimes, store
from core.repos import git, moon_stashes
from core.store import Astray

SESSIONS = os.path.expanduser("~/.claude/projects")
# what a token of each kind costs the week's use, next to a token of input
WEIGHTS = {"input_tokens": 1, "output_tokens": 5, "cache_read_input_tokens": 0.1, "cache_creation_input_tokens": 2}
# the kinds of quest a voyage takes up, as the cards of its feed name them
KINDS = ("walk", "fix", "tests", "lab", "survey", "bounty", "bonvoya", "review")
OUTCOMES = ("pass", "partial", "fail")
# the folders of a screenshot, which the page is served from
SHOWN = ("logs/", "data/", "tools/")
NO_REPLIES = {"verdicts": {}, "answers": {}, "steers": {}, "messages": []}
VERDICTS = ("keep", "toss")
# how the navigator may steer the item underway, heeded at the agent's next look
STEERS = {"skip": "skip it, and move on", "deeper": "go deeper before moving on"}
LONGEST = 4000


def now():
    # with its offset, since a voyage is measured against the times of the sessions
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


# --- the log

def moons():
    """The ids of the moon voyages, oldest first."""
    return store.load("fleet").get("moons", [])


def current():
    """The id of the moon voyage underway."""
    last = moons()[-1:]
    if not last or store.load(last[0]).get("ended"):
        raise Astray("no moon voyage is underway; begin one with start")
    return last[0]


@contextlib.contextmanager
def edit():
    """Gives the moon voyage underway to be changed, and counts its tokens."""
    id = current()
    used = tokens_since(store.load(id)["started"])
    with store.edit(id) as moon:
        yield moon
        moon["tokens"]["used"] = used


def tokens_since(start):
    """The weighted tokens of every session on this computer since [start], each message counted once."""
    start = datetime.datetime.fromisoformat(start)
    usages = {}
    for path in glob.glob(os.path.join(SESSIONS, "**/*.jsonl"), recursive=True):
        if os.path.getmtime(path) < start.timestamp():
            continue
        with open(path, encoding="utf-8", errors="ignore") as file:
            for line in file:
                if '"usage"' not in line:
                    continue
                try:
                    entry = json.loads(line)
                    message = entry["message"]
                    if datetime.datetime.fromisoformat(entry["timestamp"].replace("Z", "+00:00")) >= start:
                        usages[message["id"]] = message["usage"]
                except (ValueError, KeyError, TypeError):
                    continue
    return round(sum((usage.get(kind) or 0) * weight for usage in usages.values() for kind, weight in WEIGHTS.items()))


def enter(moon, kind, text):
    moon["entries"].append({"at": now(), "kind": kind, "text": text})


def item_underway(moon):
    return next((it for it in moon["items"] if it["status"] == "underway"), None)


def working_item(moon):
    item = item_underway(moon)
    if not item:
        raise Astray("no item is underway")
    return item


def shot_of(path):
    """The part of a record that holds the screenshot at [path], if there is one."""
    if path and not path.startswith(SHOWN):
        raise Astray(f"a shot is kept under {', '.join(SHOWN)} as logs/moon/walks/foo/shot.png")
    return {"shot": path} if path else {}


def start(focus, tokens, item=(), at=None):
    # a second voyage on the same day takes the next number, as moon-2026-12-23-2
    day = f"moon-{store.today()}"
    id = next(it for it in (day, *(f"{day}-{number}" for number in range(2, 100))) if not store.exists(it))
    moon = {"id": id, "focus": focus, "started": at or now(), "tokens": {"used": 0, "limit": tokens},
            "items": [{"name": it, "status": "open"} for it in item], "bounties": [], "questions": [], "entries": []}
    enter(moon, "note", "The voyage is underway.")
    with store.edit("fleet") as fleet:
        store.save(id, moon)
        fleet.setdefault("moons", []).append(id)


def begin(item, gist, kind=None):
    """Takes up an item, planned or new, and leaves the one before open."""
    with edit() as moon:
        before = item_underway(moon)
        if before:
            before["status"] = "open"
        taken = next((it for it in moon["items"] if it["name"].lower() == item.lower()), None)
        if not taken:
            taken = {"name": item}
            moon["items"].append(taken)
        taken.update(status="underway", gist=gist, **({"kind": kind} if kind else {}))
        enter(moon, "started", taken["name"])


def step(text, turn=None, shot=None):
    """Records a step of the item underway as it is taken: a step as planned, or with [turn], one that went another way."""
    with edit() as moon:
        working_item(moon).setdefault("steps", []).append({"text": text, **({"turn": turn} if turn else {}), **shot_of(shot)})


def done(note, stash=(), shot=None, outcome=None, doc=None):
    """Finishes the item underway, recording the latest stash of each repository of [stash] that no other item holds."""
    with edit() as moon:
        item = working_item(moon)
        has_turned = any(it.get("turn") for it in item.get("steps", []))
        item.update(status="done", note=note, outcome=outcome or ("partial" if has_turned else "pass"), **shot_of(shot))
        if doc:
            item["doc"] = doc
        if stash:
            item["stashes"] = [{"repo": repo, "hash": unheld_stash(moon, repo)} for repo in stash]
        enter(moon, "finished", item["name"])


def unheld_stash(moon, repo):
    """The hash of the latest moon stash in [repo] that no item of [moon] holds, whatever its name, as a walk may end in a fix."""
    held = {stash["hash"] for item in moon["items"] for stash in item.get("stashes", [])}
    stash = next((it for it in moon_stashes() if it["repo"] == repo and it["hash"] not in held), None)
    if not stash:
        raise Astray(f"every moon stash of {repo} is held by an item already")
    return stash["hash"]


def note(text):
    with edit() as moon:
        enter(moon, "note", text)


def bounty(name, gist):
    doc = bounties.find(f"{name}.md")
    if not doc:
        raise Astray(f"write {bounties.BOUNTIES}/{name}.md first")
    with edit() as moon:
        moon["bounties"].append({"name": name, "gist": gist, "doc": doc})
        enter(moon, "bounty", name)
    chimes.ring("wanted")


def ask(text, recommendation):
    with edit() as moon:
        moon["questions"].append({"id": str(len(moon["questions"]) + 1), "text": text, "recommendation": recommendation})
        enter(moon, "question", text)
    chimes.ring("wanted")


def say(text):
    """Replies in the voyage's exchange, beside the navigator's words."""
    with edit() as moon:
        moon.setdefault("exchange", []).append({"at": now(), "text": text})


def end(summary, first=None):
    with edit() as moon:
        if item_underway(moon):
            raise Astray("finish the item underway first")
        moon.update(ended=now(), summary=summary, first=first)
        enter(moon, "note", "The voyage is over.")
    chimes.ring("watch")


def tokens():
    with edit() as moon:
        count = moon["tokens"]
    print(f"{count['used']:,} of {count['limit']:,} ({count['used'] / count['limit']:.0%})")


# --- the navigator's replies

def replies_to(id):
    return {**NO_REPLIES, **store.load(f"replies-{id}", {"id": id, **NO_REPLIES})}


def reply(body):
    """Keeps one reply from the page, which must be about something on the voyage."""
    id, kind, about, text = (body.get(it) for it in ("moon", "kind", "about", "text"))
    if id not in moons():
        raise Astray("no such moon voyage")
    if not isinstance(text, str) or len(text) > LONGEST:
        raise Astray("a reply is text, and not a long one")
    moon, text = store.load(id), text.strip()
    kept_in, is_known = {
        "verdict": ("verdicts", text in (*VERDICTS, "") and any(it["name"] == about for it in moon["bounties"])),
        "answer": ("answers", any(it["id"] == about for it in moon["questions"])),
        "steer": ("steers", text in (*STEERS, "") and any(it["name"] == about for it in moon["items"])),
        "message": ("messages", bool(text)),
    }.get(kind, (None, False))
    if not is_known:
        raise Astray("nothing on the voyage to reply to")
    with store.edit(f"replies-{id}", {"id": id, **NO_REPLIES}) as given:
        if kind == "message":
            given["messages"].append({"at": store.now(), "text": text})
        elif text:
            given.setdefault(kept_in, {})[about] = text
        else:
            # an answer taken back is an answer not given
            given.get(kept_in, {}).pop(about, None)


def replies(moon=None, new=False):
    """Prints what the navigator answered on the page, or only what is [new] since the last look at that."""
    sailed = moons()
    id = moon or (sailed[-1] if sailed else None)
    if not id:
        raise Astray("no moon voyage has sailed")
    given = replies_to(id)
    if new:
        return tell_new(id, given)
    voyage = store.load(id)
    for it in voyage["bounties"]:
        print(f"{given['verdicts'].get(it['name'], 'unsorted'):9}{it['name']}")
    for it in voyage["questions"]:
        print(f"{it['id']}. {it['text']}\n   {given['answers'].get(it['id'], 'unanswered')}")
    for it in given["messages"]:
        print(f"{it['at']}  {it['text']}")


def tell_new(id, given):
    """Prints each reply given, changed or taken back since the last look, and remembers this one."""
    with store.edit(id) as moon:
        heard = {**NO_REPLIES, "messages": 0, **moon.get("heard", {})}
        moon["heard"] = {**{it: given[it] for it in ("verdicts", "answers", "steers")}, "messages": len(given["messages"])}
    questions = {it["id"]: it["text"] for it in moon["questions"]}
    for name, steer in changes(heard["steers"], given["steers"]):
        print(f"steer {name}: {STEERS.get(steer, 'taken back')}")
    for name, verdict in changes(heard["verdicts"], given["verdicts"]):
        print(f"verdict {name}: {verdict or 'taken back'}")
    for id, answer in changes(heard["answers"], given["answers"]):
        print(f"answer {id} ({questions.get(id, '?')}): {answer or 'taken back'}")
    for it in given["messages"][heard["messages"]:]:
        print(f"word: {it['text']}")


def changes(before, after):
    """Each key whose value is not what it was, with its value or `None` when it is gone."""
    return [(it, after.get(it)) for it in {**before, **after} if (before.get(it) or None) != (after.get(it) or None)]


# --- the work the page shows

def work_of(short):
    """The message and diff of a stash or commit that a moon voyage names, or `None` for any other."""
    shape = ("--no-color", "--no-ext-diff", "--stat", "--patch")
    for item in (item for id in moons() for item in store.load(id)["items"]):
        if item.get("commit") == short:
            return git(item.get("repo", "."), "show", *shape, "--format=%B", short, "--")
        for stash in item.get("stashes", []):
            if stash["hash"] == short:
                diff = git(stash["repo"], "stash", "show", "--include-untracked", *shape, short)
                return None if diff is None else f"moon: {item['name']}\n\n{diff}"
    return None
