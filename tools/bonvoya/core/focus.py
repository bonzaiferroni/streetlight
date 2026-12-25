"""The focus: what the porthole shows, as a stack of levels from the parlay down to a question."""
import contextlib
import json
import os
import re

import realm
from core import bounties, chimes, cli, exchange, log, rulings, speech, store, voyages
from core.store import Astray

EMPTY = {"stack": [], "seq": 0, "state": "waiting", "note": ""}
# each kind of level with its depth and the name it is spoken by; setting one drops those as deep or deeper
KINDS = {"parlay": (0, "Parlay"), "bounty": (1, "Bounty"), "item": (2, "Sweep item"), "choice": (3, "Question"), "wording": (3, "Wording"), "review": (3, "Review")}


# the parts of a level the page counts on, kept even when empty
KEPT = ("kind", "name", "options", "rounds")


def depth_of(level):
    return KINDS[level["kind"]][0]


# --- the stack

def load():
    return store.load("focus", EMPTY)


@contextlib.contextmanager
def edit(state="waiting", note=""):
    """Gives the focus to be changed, after which it waits on the navigator, or is in the [state] given."""
    with store.edit("focus", EMPTY) as focus:
        yield focus
        focus.update(state=state, note=note, at=store.now())


def bounty_of(focus):
    """The bounty on the focus, or an empty one."""
    return next((it for it in focus["stack"] if it["kind"] == "bounty"), {})


def mark_sweep(focus, name, status):
    """Marks the item called [name] in the sweep of the bounty on the focus, if it is one."""
    for entry in bounty_of(focus).get("sweep", []):
        if entry["name"].lower() == name.lower():
            entry["status"] = status


def put(level, logged, say=None, is_over=False, paths=()):
    """Puts [level] on deck, in place of those as deep or deeper or, when it [is_over], on top of them all. It lies at
    [paths], is told in the log as [logged], and is spoken when the voice is on, with [say] in place of its name."""
    level = {key: value for key, value in level.items() if key in KEPT or value not in (None, "", [])}
    locate(level, paths)
    with edit() as focus:
        focus["seq"] += 1
        level["id"] = f"{level['kind']}-{focus['seq']}"
        kept = [it for it in focus["stack"] if (it["kind"] != level["kind"] if is_over else depth_of(it) < depth_of(level))]
        focus["stack"] = [*kept, level]
        # a parlay is of the voyage underway, and the levels below it are of the same one
        if level["kind"] == "parlay" or not focus.get("voyage"):
            focus["voyage"] = voyages.current()
        if level["kind"] == "item":
            mark_sweep(focus, level["name"], "underway")
    if logged:
        log.add(logged, level["name"])
    chimes.ring("wanted")
    speech.announce(say or spoken_name(level))
    return level


def spoken_name(level):
    name = re.sub(r"[`*_\[\]]|\(.*?\)", "", level["name"])
    return f"{'Side quest' if level.get('side') else KINDS[level['kind']][1]} on deck: {name}."


def locate(level, paths=()):
    """Marks where [level] lies in the realm: the files of [paths], or else those its text names."""
    known = realm.geography()["places"]
    where = [it for it in dict.fromkeys(paths) if it in known]
    where = where or realm.places_in(json.dumps([level.get(it) for it in ("gist", "body", "cargo", "impact", "questions", "calls")], ensure_ascii=False))
    for key, value in (("where", where), ("track", realm.track_of(where))):
        level.pop(key, None)
        if value:
            level[key] = value


# --- the levels, as the agent sets them

def show():
    focus = load()
    for level in focus["stack"]:
        print(f"{'  ' * depth_of(level)}{level['kind']} {level['id']}: {level['name']}")
    print(f"{focus['state']}{': ' + focus['note'] if focus['note'] else ''}")


def parlay(name, body="", bounty=(), say=None):
    put({"kind": "parlay", "name": name, "body": body, "bounties": list(bounty)}, None, say)


def bounty(name, gist=None, doc=None, body="", sweep=(), say=None):
    """Focuses a bounty, taking its gist, document and links from the item of that name, which is then underway."""
    with store.edit(voyages.current()) as voyage:
        item = next(iter(voyages.find(voyages.items_of(voyage), name)), {})
        if item.get("status") == "open":
            voyages.set_status(voyage, item, "underway")
    put({"kind": "bounty", "name": item.get("name", name), "gist": gist or item.get("gist"), "body": body, "doc": doc or item.get("doc"),
         "links": item.get("links"), "sweep": [{"name": it, "status": "open"} for it in sweep]}, "bounty", say)


def item(name, gist="", body="", cargo=(), impact=(), ask=(), link=(), step=(), side=False, say=None):
    """Focuses an item of the sweep, or a side quest."""
    put({"kind": "item", "name": name, "gist": gist, "body": body, "cargo": list(cargo), "impact": list(impact), "questions": list(ask),
         "links": voyages.pages(link), "steps": list(step), "side": side or None}, "side quest" if side else "item", say)


def porthole(name=None, gist=None, link=(), step=(), clear=False):
    """Shows a side quest until it is cleared."""
    if clear:
        with store.edit("focus", EMPTY) as focus:
            focus["stack"] = [it for it in focus["stack"] if not it.get("side")]
    elif name and gist:
        item(name, gist, link=link, step=step, side=True)
    else:
        raise Astray("the porthole needs a name and a gist, or --clear")


def ask(text, body="", option=(), recommend=None, say=None):
    """Gives a question the whole porthole, its options written as `Label: what it means`."""
    if recommend is not None and not 0 < recommend <= len(option):
        raise Astray(f"--recommend names an option from 1 to {len(option)}")
    options = [{"label": label, "detail": detail} for label, _, detail in (it.partition(": ") for it in option)]
    put({"kind": "choice", "name": text, "body": body, "options": options, "recommended": None if recommend is None else recommend - 1}, "asked", say)


def roll(title, draft, source=None, say=None):
    """Puts the section of documentation in the file [draft] up for flags, or its next version when it is up already."""
    text, draft = cli.text_of_file(draft), None if draft == "-" else os.path.abspath(draft)
    with store.edit("focus", EMPTY) as focus:
        top = focus["stack"][-1] if focus["stack"] else {}
        is_up = top.get("kind") == "wording" and top["name"] == title
        if is_up:
            # the flags of each round, the first having made the second version
            flags, is_training = exchange.last_round(top["id"], len(top["versions"]))
            top["rounds"].append(flags)
            top["versions"].append(text)
            top["draft"] = draft
            focus.update(state="waiting", note="", at=store.now())
    if is_up:
        if is_training:
            rulings.keep_round(top, flags)
        version = len(top["versions"])
        chimes.ring("wanted")
        speech.announce(say or f"Version {version} of {title} is up.")
    else:
        version, top = 1, put({"kind": "wording", "name": title, "versions": [text], "rounds": [], "source": source, "draft": draft}, None, say)
    log.add("roll", f"{title} v{version}")
    print(f"{top['id']} v{version}")


def where(path):
    """Marks where what is on deck lies, by the files it touches."""
    known = realm.geography()["places"]
    lost = [it for it in path if it not in known]
    if lost:
        raise Astray(f"not on the map: {', '.join(lost)}")
    with store.edit("focus", EMPTY) as focus:
        locate(top_of(focus), path)


def top_of(focus):
    return focus["stack"][-1] if focus["stack"] else voyages.stop("the focus is empty")


def note(text):
    """Tells the porthole what the agent is doing."""
    with edit("working", text):
        pass


def clear():
    store.save("focus", {**EMPTY, "seq": load()["seq"]})


# --- the wake: what an item swept leaves on its bounty

def wake_of(summary=None, demo=(), commit=None, delta=None, call=(), follow=(), quest=()):
    """The parts of a wake that were given."""
    parts = {"summary": summary, "demos": voyages.pages(demo), "commit": commit, "delta": delta, "calls": list(call), "follows": list(follow), "quests": list(quest)}
    return {key: value for key, value in parts.items() if value}


def pop(done=False, toss=False, **wake):
    """Takes the deepest level off the focus. An item done, or a moon stash tossed, is marked so and leaves its wake."""
    given = wake_of(**wake)
    with edit() as focus:
        level = top_of(focus)
        if toss and "stashes" not in level:
            raise Astray("only a moon stash is tossed")
        focus["stack"].pop()
        is_swept = (done or toss) and level["kind"] == "item"
        if is_swept:
            mark_sweep(focus, level["name"], "dropped" if toss else "done")
            if bounty_of(focus):
                bounty_of(focus)["wake"] = {"name": level["name"], **given}
    if not is_swept:
        return
    if "stashes" in level:
        # a stash is an item of its voyage as well
        settle_stash(level["name"], "dropped" if toss else "done")
    log.add("tossed" if toss else "swept", level["name"])


def settle_stash(name, status):
    """Marks the voyage's item of a stash. A tossed stash leaves its bounty open."""
    with store.edit(voyages.current()) as voyage:
        found = next((it for it in voyages.items_of(voyage) if it["name"] == name), None)
        if found:
            voyages.set_status(voyage, found, status)
    if found and status == "done":
        bounties.follow(found)


def amend_wake(**wake):
    """Amends the wake of the last item swept, as after a follow-up edit."""
    with store.edit("focus", EMPTY) as focus:
        last_wake(focus).update(wake_of(**wake))


def last_wake(focus):
    return bounty_of(focus).get("wake") or voyages.stop("no item has been swept on this bounty")


def review(body="", say=None):
    """Stages a review of the last item swept over what is on deck, and `pop` closes back to it."""
    wake = last_wake(load())
    put({"kind": "review", "name": f"Review: {wake['name']}", "wake": wake, "body": body}, None, say, is_over=True)
    log.add("review", wake["name"])
