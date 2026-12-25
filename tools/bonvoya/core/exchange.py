"""What the navigator sends from the porthole, kept in order until the agent hears it, and the agent's replies."""
import os
import time

from core import cuts, log, rulings, speech, store
from core.store import Astray

LONGEST = 4000
MOST_FLAGS = 50
AWAIT_POLL_S = 0.5
# each kind of event as the voyage log tells it, of the level it is about
TOLD = {
    "greenlight": lambda event, level: f"greenlit {level['name']}",
    "answer": lambda event, level: f"answered {level['name']}: {event['text'][:80]}",
    "flags": lambda event, level: f"flagged {len(event['flags'])} in {level['name']} v{event['version']}",
    "cut": lambda event, level: f"cut from {level['name']}: {event['text'][:80]}",
    "settle": lambda event, level: f"settled {level['name']}",
    "revisit": lambda event, level: f"revisit {level.get('wake', {}).get('name', level['name'])}",
    "voice": lambda event, level: f"said: {event['text'][:80]}",
}


def events():
    return store.load("events", {"events": []})["events"]


def take(body):
    """Keeps one event from the page, which must be about a level of the focus unless it is spoken."""
    kind, about, text = body.get("kind"), body.get("about", ""), body.get("text", "")
    if kind not in TOLD or not isinstance(text, str) or len(text) > LONGEST:
        raise Astray("no such event")
    focus = store.load("focus", {"stack": []})
    level = next((it for it in focus["stack"] if it["id"] == about), None)
    if not level and kind != "voice":
        raise Astray("nothing on the focus to answer")
    if kind == "revisit" and level["kind"] != "bounty":
        raise Astray("a revisit is of the bounty's wake")
    event = {"at": store.now(), "kind": kind, "about": about, "text": text.strip()}
    if kind == "flags":
        if level["kind"] != "wording":
            raise Astray("flags are for a roll")
        event.update(flags=flags_of(body.get("flags")), version=len(level["versions"]), training=body.get("training") is True)
    if kind == "cut":
        event["version"] = cut(about, body)
    with store.edit("events", {"events": []}) as kept:
        event["seq"] = len(kept["events"]) + 1
        kept["events"].append(event)
    if kind == "settle" and any(it.get("training") for it in rounds_of(about)):
        rulings.keep("settled", level["name"], source=level.get("source"), version=len(level["versions"]), text=level["versions"][-1])
    log.add("navigator", TOLD[kind](event, level), voyage=focus.get("voyage"))


def cut(about, body):
    """Cuts a passage from the roll with the id [about], and from the draft the agent works in. Returns the version made."""
    with store.edit("focus") as focus:
        roll = next(it for it in focus["stack"] if it["id"] == about)
        if roll["kind"] != "wording" or not isinstance(body.get("start"), int) or body["start"] < 0:
            raise Astray("a cut is of a passage in a roll")
        text, version = roll["versions"][-1], len(roll["versions"])
        if body.get("version") != version or last_round(about, version)[0]:
            raise Astray("the next version is on its way")
        after = cuts.cut(text, body["start"], body["text"])
        draft = roll.get("draft")
        if draft and os.path.isfile(draft):
            with open(draft, encoding="utf-8") as file:
                if file.read().strip() != text.strip():
                    raise Astray("the next version is on its way")
            with open(draft, "w", encoding="utf-8") as file:
                file.write(after + "\n")
        roll["versions"].append(after)
        roll["rounds"].append([])
        roll.setdefault("cuts", {})[str(version + 1)] = body["text"].strip()
    return version + 1


def flags_of(given):
    """The flags the page sent, each a text and a reason."""
    is_list = isinstance(given, list) and 0 < len(given) <= MOST_FLAGS
    if not is_list or any(not isinstance(it, dict) or not isinstance(it.get("text"), str) or not isinstance(it.get("reason", ""), str) for it in given):
        raise Astray("a flag is text and a reason")
    return [{"text": it["text"][:LONGEST], "reason": it.get("reason", "")[:LONGEST].strip()} for it in given]


def rounds_of(roll):
    """Each event of flags sent on the roll with the id [roll]."""
    return [it for it in events() if it["about"] == roll and it["kind"] == "flags"]


def last_round(roll, version):
    """The flags sent last on [version] of the roll with the id [roll], and whether they are for training."""
    sent = [it for it in rounds_of(roll) if it["version"] == version]
    return (sent[-1]["flags"], sent[-1].get("training", False)) if sent else ([], False)


def describe(event, level):
    """One event as the agent reads it."""
    head = f"{event['kind']} {event['about']}".strip() + (f" ({level['name']})" if level else "")
    if event["kind"] == "flags":
        head += f" on v{event['version']}" + (", for training" if event.get("training") else "")
    if event["kind"] == "cut":
        head += f", now v{event['version']}"
    flags = [f"\n  {i}. \"{it['text']}\"" + (f" — {it['reason']}" if it["reason"] else "") for i, it in enumerate(event.get("flags", []), 1)]
    return head + (f": {event['text']}" if event["text"] else "") + "".join(flags)


def await_events():
    """Waits for what the navigator sends, prints it, and tells the porthole the agent is on it. A cut asks nothing of
    the agent, so it is told with what comes next."""
    while all(it["kind"] == "cut" for it in events()[store.load("heard", {"count": 0})["count"]:]):
        time.sleep(AWAIT_POLL_S)
    with store.edit("heard", {"count": 0}) as heard:
        sent = events()
        new, heard["count"] = sent[heard["count"]:], len(sent)
        with store.edit("focus", {"stack": [], "seq": 0}) as focus:
            focus.update(state="working", note="", at=store.now())
    levels = {it["id"]: it for it in focus["stack"]}
    for event in new:
        print(describe(event, levels.get(event["about"])))


def say(text):
    """Replies in the exchange of the level on deck, spoken by the page while voice mode is on."""
    stack = store.load("focus", {"stack": []})["stack"]
    speech.say_on_page(text, stack[-1]["id"] if stack else None)


def set_config(body):
    """Keeps the navigator's settings from the page: `voice`, whether a new level is spoken aloud, and `bell`, whether a
    bell rings for what wants them."""
    if not body or not set(body) <= {"voice", "bell"} or not all(isinstance(it, bool) for it in body.values()):
        raise Astray("no such setting")
    with store.edit("config", {}) as config:
        config.update(body)
