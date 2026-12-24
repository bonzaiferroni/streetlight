#!/usr/bin/env python3
"""Keeps the Moon Log: the record of a moon voyage, for the bonvoya page. Run with no arguments for usage."""
import argparse
import datetime
import glob
import json
import os
import re
import subprocess
import sys

import bonvoya

VOICE = "/tmp/kokoro-tts.fifo"
SESSIONS = os.path.expanduser("~/.claude/projects")

# what a token of each kind costs the week's use, next to a token of input
WEIGHTS = {"input_tokens": 1, "output_tokens": 5, "cache_read_input_tokens": 0.1, "cache_creation_input_tokens": 2}


def now():
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def current():
    """The moon voyage underway."""
    moons = bonvoya.load("fleet").get("moons", [])
    moon = bonvoya.load(moons[-1]) if moons else None
    if not moon or moon.get("ended"):
        sys.exit("no moon voyage is underway; begin one with start")
    return moon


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


def save(moon):
    moon["tokens"]["used"] = tokens_since(moon["started"])
    bonvoya.save(moon["id"], moon)


def speak(text):
    """Says [text] aloud, or carries on in silence when no one is listening."""
    try:
        pipe = os.open(VOICE, os.O_WRONLY | os.O_NONBLOCK)
    except OSError:
        print("the voice is not listening", file=sys.stderr)
        return
    with os.fdopen(pipe, "w") as file:
        file.write(text + "\n")


# the kinds of quest a voyage takes up, as the cards of its feed name them
KINDS = ("walk", "tests", "lab", "survey", "bounty", "bonvoya", "review")


def enter(moon, kind, text, **more):
    moon["entries"].append({"at": now(), "kind": kind, "text": text, **more})


def item_underway(moon):
    return next((it for it in moon["items"] if it["status"] == "underway"), None)


def start(args):
    # a second voyage on the same day takes the next number, as moon-2026-12-23-2
    name, number = f"moon-{bonvoya.today()}", 1
    while os.path.exists(bonvoya.path_of(name)):
        number += 1
        name = f"moon-{bonvoya.today()}-{number}"
    moon = {"id": name, "focus": args.focus, "started": args.at or now(),
            "tokens": {"used": 0, "limit": args.tokens}, "items": [], "bounties": [], "questions": [], "entries": []}
    for item in args.item:
        moon["items"].append({"name": item, "status": "open"})
    enter(moon, "note", "The voyage is underway.")
    save(moon)
    fleet = bonvoya.load("fleet")
    fleet.setdefault("moons", []).append(name)
    bonvoya.save("fleet", fleet)


def begin(args):
    moon = current()
    underway = item_underway(moon)
    if underway:
        underway["status"] = "open"
    item = next((it for it in moon["items"] if it["name"].lower() == args.item.lower()), None)
    if not item:
        item = {"name": args.item}
        moon["items"].append(item)
    item["status"] = "underway"
    item["gist"] = args.gist
    if args.kind:
        item["kind"] = args.kind
    enter(moon, "started", args.item)
    save(moon)
    speak(args.say or args.gist)


def stash_of(repo, item_name):
    """The hash of the latest stash in [repo], which must be the one named for the item."""
    shown = subprocess.run(["git", "-C", os.path.join(bonvoya.ROOT, repo), "stash", "list", "-1", "--format=%h %gs"],
                           check=True, capture_output=True, text=True).stdout.strip()
    short, _, name = shown.partition(" ")
    if not name.endswith(f": moon: {item_name}"):
        sys.exit(f"the latest stash of {repo} is not named 'moon: {item_name}'")
    return short


def done(args):
    """Finishes the item underway, recording the latest stash of each repository named."""
    moon = current()
    item = item_underway(moon) or sys.exit("no item is underway")
    stashes = [{"repo": repo, "hash": stash_of(repo, item["name"])} for repo in args.stash]
    item["status"] = "done"
    item["note"] = args.note
    if args.shot:
        if not args.shot.startswith(("logs/", "data/", "tools/")):
            sys.exit("a shot is kept under logs, data or tools, as logs/moon/walks/foo/vista.png")
        item["shot"] = args.shot
    if args.doc:
        item["doc"] = args.doc
    # how it came out: given, or a pass when nothing turned and a partial when something did
    item["outcome"] = args.outcome or ("partial" if any(it.get("turn") for it in item.get("steps", [])) else "pass")
    if stashes:
        item["stashes"] = stashes
    enter(moon, "finished", item["name"])
    save(moon)
    if args.say:
        speak(args.say)


def step(args):
    """Records a step of the item underway as it is taken: a step as planned, or with --turn, one that went another way."""
    moon = current()
    item = item_underway(moon) or sys.exit("no item is underway")
    taken = {"text": args.text}
    if args.turn:
        taken["turn"] = args.turn
    if args.shot:
        if not args.shot.startswith(("logs/", "data/", "tools/")):
            sys.exit("a shot is kept under logs, data or tools, as logs/moon/walks/foo/shot.png")
        taken["shot"] = args.shot
    item.setdefault("steps", []).append(taken)
    save(moon)


def note(args):
    moon = current()
    enter(moon, "note", args.text)
    save(moon)
    if args.say:
        speak(args.say)


def bounty(args):
    moon = current()
    doc = f"logs/bounty/{args.name}.md"
    if not os.path.isfile(os.path.join(bonvoya.ROOT, doc)):
        sys.exit(f"write {doc} first")
    moon["bounties"].append({"name": args.name, "gist": args.gist, "doc": doc})
    enter(moon, "bounty", args.name)
    save(moon)


def ask(args):
    moon = current()
    number = len(moon["questions"]) + 1
    moon["questions"].append({"id": str(number), "text": args.text, "recommendation": args.recommendation})
    enter(moon, "question", args.text)
    save(moon)


def end(args):
    moon = current()
    if item_underway(moon):
        sys.exit("finish the item underway first")
    moon["ended"] = now()
    moon["summary"] = args.summary
    moon["first"] = args.first
    enter(moon, "note", "The voyage is over.")
    save(moon)
    if args.say:
        speak(args.say)


def tokens(args):
    moon = current()
    save(moon)
    used, limit = moon["tokens"]["used"], moon["tokens"]["limit"]
    print(f"{used:,} of {limit:,} ({used / limit:.0%})")


def replies(args):
    """Prints what the navigator answered on the page, or with --new only what changed since the last --new."""
    moons = bonvoya.load("fleet").get("moons", [])
    name = args.moon or (moons[-1] if moons else sys.exit("no moon voyage has sailed"))
    moon, given = bonvoya.load(name), bonvoya.load_replies(name)
    if args.new:
        return print_new_replies(moon, given)
    for it in moon["bounties"]:
        print(f"{given['verdicts'].get(it['name'], 'unsorted'):9}{it['name']}")
    for it in moon["questions"]:
        print(f"{it['id']}. {it['text']}\n   {given['answers'].get(it['id'], 'unanswered')}")
    for it in given["messages"]:
        print(f"{it['at']}  {it['text']}")


def print_new_replies(moon, given):
    """Prints each verdict, answer and word the navigator gave since the last look, and remembers this look."""
    heard = moon.get("heard", {"verdicts": {}, "answers": {}, "messages": 0})
    for name, steer in given.get("steers", {}).items():
        if heard.get("steers", {}).get(name) != steer:
            meaning = {"skip": "skip it, and move on", "deeper": "go deeper before moving on"}.get(steer, "taken back")
            print(f"steer {name}: {meaning}")
    for name, verdict in given["verdicts"].items():
        if heard["verdicts"].get(name) != verdict:
            print(f"verdict {name}: {verdict or 'taken back'}")
    questions = {it["id"]: it["text"] for it in moon["questions"]}
    for id, answer in given["answers"].items():
        if heard["answers"].get(id) != answer:
            print(f"answer {id} ({questions.get(id, '?')}): {answer or 'taken back'}")
    for it in given["messages"][heard["messages"]:]:
        print(f"word: {it['text']}")
    moon["heard"] = {"verdicts": dict(given["verdicts"]), "answers": dict(given["answers"]), "messages": len(given["messages"]),
                     "steers": dict(given.get("steers", {}))}
    # a look leaves the tokens as they are, so a voyage looked over after it ended keeps its count
    bonvoya.save(moon["id"], moon)


def say(args):
    """Replies in the voyage's exchange, beside the navigator's words."""
    moon = current()
    moon.setdefault("exchange", []).append({"at": now(), "text": args.text})
    save(moon)


def main():
    parser = argparse.ArgumentParser(description="Keeps the Moon Log of a moon voyage, for the bonvoya page.")
    commands = parser.add_subparsers(dest="command", required=True)

    def command(name, run, help, *arguments):
        sub = commands.add_parser(name, help=help)
        sub.set_defaults(run=run)
        for argument in arguments:
            sub.add_argument(argument)
        return sub

    sub = command("start", start, "begin a moon voyage", "focus")
    sub.add_argument("--tokens", type=int, required=True, help="the most the voyage may use, weighted as WEIGHTS")
    sub.add_argument("--item", action="append", default=[], help="an item planned at the outset; repeat for each")
    sub.add_argument("--at", help="when the voyage began, as 2026-12-19T20:00:00-07:00; defaults to now")
    sub = command("begin", begin, "take up an item, and say its gist aloud", "item", "gist")
    sub.add_argument("--say")
    sub.add_argument("--kind", choices=KINDS, help="the kind of quest, shown on its card")
    sub = command("step", step, "record a step of the item underway", "text")
    sub.add_argument("--turn", help="how the step went other than planned")
    sub.add_argument("--shot", help="a screenshot of the turn, under logs, data or tools")
    sub = command("done", done, "finish the item underway, with the stashes that hold it", "note")
    sub.add_argument("--stash", action="append", default=[], metavar="REPO",
                     help="a repository whose latest stash holds the item, as server or .; repeat for each")
    sub.add_argument("--shot", help="the vista at the end of a walk: a screenshot of where it came out, under logs, data or tools")
    sub.add_argument("--outcome", choices=("pass", "partial", "fail"), help="how it came out; a pass, or a partial when a step turned, if not given")
    sub.add_argument("--doc", help="the item's report, such as a walk's, from the repository root; read from its card, with no verdict")
    sub.add_argument("--say")
    command("note", note, "add a line to the log", "text").add_argument("--say")
    command("bounty", bounty, "list a bounty written on the voyage", "name", "gist")
    command("ask", ask, "leave a question for the morning", "text", "recommendation")
    sub = command("end", end, "end the voyage", "summary")
    sub.add_argument("--first", help="what to look at first")
    sub.add_argument("--say")
    command("tokens", tokens, "count the tokens used so far")
    sub = command("replies", replies, "read the navigator's answers")
    sub.add_argument("moon", nargs="?")
    sub.add_argument("--new", action="store_true", help="only what changed since the last --new, as between items")
    command("say", say, "reply in the voyage's exchange", "text")
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
