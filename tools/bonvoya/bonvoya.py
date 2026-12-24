#!/usr/bin/env python3
"""Charts voyages for the bonvoya page, and serves it with the labs. Run with no arguments for usage."""
import argparse
import contextlib
import datetime
import fcntl
import functools
import http.server
import io
import json
import os
import re
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request

import realm

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../.."))
DATA = os.environ.get("BONVOYA_DATA") or os.path.join(ROOT, "logs/bonvoya")
PORT = 8765
SERVED = ("tools", "logs", "data")
# the bounties, each in the folder of its voyage or loose, and found by name so that a move breaks no chart
BOUNTIES = "docs/bounty"
RESERVED = ("fleet", "log", "porthole", "focus", "events", "heard", "config", "spoken", "realm")
MOON_FILES = ("moon-", "replies-")
VERDICTS = ("keep", "toss")
LONGEST_REPLY = 4000
# how the navigator may steer the item underway on a moon voyage, heeded at the agent's next look
STEERS = ("skip", "deeper")
STATUSES = ("open", "underway", "partial", "done", "dropped")
# the levels of focus, broadest first; setting one drops those as deep or deeper
DEPTHS = {"parlay": 0, "bounty": 1, "item": 2, "choice": 3, "wording": 3, "review": 3}
EVENT_KINDS = ("greenlight", "answer", "flags", "settle", "revisit", "voice")
# the repositories a moon stash may be kept in
STASH_REPOS = (".", "server")
AWAIT_POLL_S = 0.5
REALM_FRESH_S = 60
# a second of the page's audio: 16 kHz mono float32
RATE_BYTES = 16000 * 4
VOICE = "/tmp/kokoro-tts.fifo"
LABELS = {"parlay": "Parlay", "bounty": "Bounty", "item": "Sweep item", "choice": "Question", "wording": "Wording", "review": "Review"}


def path_of(name):
    return os.path.join(DATA, f"{name}.js")


def load(name):
    """The object a data file hands to its call, as `voyage({...});`."""
    if not os.path.isfile(path_of(name)):
        sys.exit(f"no such chart: {name}")
    text = open(path_of(name), encoding="utf-8").read()
    return json.loads(text[text.index("(") + 1:text.rindex(")")])


def save(name, value):
    # the page's window has a focus() of its own
    call = "onDeck" if name == "focus" else name if name in RESERVED else name.split("-")[0] if name.startswith(MOON_FILES) else "voyage"
    body = json.dumps(value, indent=2, ensure_ascii=False)
    draft = path_of(name) + ".tmp"
    with open(draft, "w", encoding="utf-8") as file:
        file.write(f"{call}({body});\n")
    os.replace(draft, path_of(name))


@contextlib.contextmanager
def locked(name):
    """Holds the chart [name] while it is read and rewritten, against the server and the commands alike."""
    with open(os.path.join(DATA, f".{name}.lock"), "w") as file:
        fcntl.flock(file, fcntl.LOCK_EX)
        yield


def add_to_log(entry, voyage=None):
    """Adds [entry] to the voyage log, under [voyage] or the voyage underway."""
    voyage = voyage or next((it for it in load("fleet")["voyages"] if load(it)["status"] == "underway"), None)
    entry = {"at": datetime.datetime.now().isoformat(timespec="minutes"), **entry}
    if voyage:
        entry["voyage"] = voyage
    with locked("log"):
        entries = load("log") if os.path.isfile(path_of("log")) else []
        save("log", [*entries, entry])


def current_id():
    for name in load("fleet")["voyages"]:
        if load(name)["status"] == "underway":
            return name
    sys.exit("no voyage is underway; name one with -v")


def match(values, text, kind):
    """The one of [values] named [text], or the only one whose name contains it."""
    exact = [it for it in values if it["name"].lower() == text.lower()]
    found = exact or [it for it in values if text.lower() in it["name"].lower()]
    if len(found) != 1:
        names = ", ".join(it["name"] for it in found or values)
        sys.exit(f"{'several' if found else 'no'} {kind} match '{text}': {names}")
    return found[0]


def tally(voyage):
    items = [item for leg in voyage.get("legs", []) for item in leg["items"]]
    return sum(it["status"] in ("done", "dropped") for it in items), len(items)


def bounty_file(doc):
    """The path of the bounty that [doc] names, in whichever folder of docs/bounty it is kept, or `None`."""
    name = os.path.basename(doc)
    for folder, _, files in os.walk(os.path.join(ROOT, BOUNTIES)):
        if name in files:
            return os.path.relpath(os.path.join(folder, name), ROOT)
    return None


def past_bounty(doc):
    """The text of a bounty deleted from docs/bounty, as git last held it, or `None`."""
    git = functools.partial(subprocess.run, cwd=ROOT, capture_output=True, text=True)
    spec = f":(glob){BOUNTIES}/**/{os.path.basename(doc)}"
    lines = git(["git", "log", "-1", "--diff-filter=D", "--name-only", "--format=%H", "--", spec]).stdout.split()
    if len(lines) < 2:
        return None
    shown = git(["git", "show", f"{lines[0]}^:{lines[1]}"])
    return shown.stdout if shown.returncode == 0 else None


def file_doc(record):
    """Deletes the bounty of an item or voyage once it is settled, when git holds it as it is, and brings it back if reopened."""
    doc = record.get("doc", "")
    if not doc.startswith(f"{BOUNTIES}/"):
        return
    name, found = os.path.basename(doc), bounty_file(doc)
    if record["status"] in ("done", "dropped", "complete"):
        if not found:
            return
        is_held = subprocess.run(["git", "ls-files", "--error-unmatch", found], cwd=ROOT, capture_output=True).returncode == 0
        if not is_held or subprocess.run(["git", "diff", "--quiet", "HEAD", "--", found], cwd=ROOT).returncode:
            print(f"{found} is kept: git does not hold it as it is, so deleting it would lose it")
        else:
            os.remove(os.path.join(ROOT, found))
            print(f"deleted {found}, to be committed with the work")
        log_bounties("completed", [doc])
    elif not found and (text := past_bounty(doc)):
        with open(os.path.join(ROOT, BOUNTIES, name), "w", encoding="utf-8") as file:
            file.write(text)
        log_bounties("reopened", [doc])


def log_bounties(kind, docs):
    """Adds a line to the voyage log that names the bounties of [docs], `kind` being `added` or `completed`."""
    names = [os.path.splitext(os.path.basename(doc))[0] for doc in docs]
    add_to_log({"kind": kind, "bounties": names})
    print(f"logged: {kind} {', '.join(names)}")


def log(args):
    for name in args.bounties:
        if not bounty_file(f"{name}.md") and not past_bounty(f"{name}.md"):
            sys.exit(f"no bounty '{name}' in {BOUNTIES}; nothing was logged")
    log_bounties(args.kind, args.bounties)


def today():
    return datetime.date.today().isoformat()


def show(args):
    for name in [args.voyage] if args.voyage else load("fleet")["voyages"]:
        voyage = load(name)
        settled, total = tally(voyage)
        print(f"{name}: {voyage['name']} [{voyage['status']}] {settled}/{total}")
        if args.voyage or voyage["status"] == "underway":
            for leg in voyage.get("legs", []):
                print(f"  {leg['name']}")
                for item in leg["items"]:
                    print(f"    {item['status']:9}{item['name']}")


def mark(args):
    name = args.voyage or current_id()
    voyage = load(name)
    items = [item for leg in voyage.get("legs", []) for item in leg["items"]]
    item = match(items, args.item, "items")
    if args.command == "underway":
        for other in items:
            if other["status"] == "underway":
                other["status"] = "open"
    item["status"] = args.command
    item["on"] = today()
    if args.note:
        item["note"] = args.note
    file_doc(item)
    save(name, voyage)
    print(f"{item['name']}: {args.command} ({'%d/%d' % tally(voyage)})")


def add(args):
    name = args.voyage or current_id()
    voyage = load(name)
    item = {"name": args.item, "gist": args.gist, "status": "open"}
    if args.doc:
        item["doc"] = args.doc
    match(voyage["legs"], args.leg, "legs")["items"].append(item)
    save(name, voyage)


def link(args):
    """Links an item to a page of the site, replacing a link of the same name."""
    if not args.path.startswith("/"):
        sys.exit("a link's path starts at the site's root, as /galaxy-foundry")
    name = args.voyage or current_id()
    voyage = load(name)
    item = match([item for leg in voyage.get("legs", []) for item in leg["items"]], args.item, "items")
    item["links"] = [it for it in item.get("links", []) if it["name"] != args.name] + [{"name": args.name, "path": args.path}]
    save(name, voyage)


def porthole(args):
    """Shows a side quest in the porthole, over the focus, until it is cleared."""
    if args.clear:
        focus = load_focus()
        focus["stack"] = [it for it in focus["stack"] if not it.get("side")]
        save("focus", focus)
        return
    if not args.name or not args.gist:
        sys.exit("the porthole needs a name and a gist, or --clear")
    args.body, args.cargo, args.impact, args.ask = None, [], [], []
    args.side = True
    focus_item(args)


def check_route(route):
    if route not in realm.route_ids():
        sys.exit(f"no trade route '{route}': {', '.join(realm.route_ids())}")


def leg(args):
    check_route(args.route)
    name = args.voyage or current_id()
    voyage = load(name)
    voyage.setdefault("legs", []).append({"name": args.name, "route": args.route, "items": []})
    save(name, voyage)


def new(args):
    if not re.fullmatch(r"[a-z0-9-]+", args.id) or args.id in RESERVED or args.id.startswith(MOON_FILES) or os.path.exists(path_of(args.id)):
        sys.exit(f"'{args.id}' is taken, or is not lowercase letters, digits and dashes")
    for route in args.routes:
        check_route(route)
    fleet = load("fleet")
    voyage = {"id": args.id, "name": args.name, "status": "planned", "gist": args.gist, "routes": args.routes, "legs": []}
    if args.doc:
        voyage["doc"] = args.doc
    save(args.id, voyage)
    fleet["voyages"].append(args.id)
    save("fleet", fleet)


def sail(args):
    for name in load("fleet")["voyages"]:
        voyage = load(name)
        if voyage["status"] == "underway" and name != args.id:
            voyage["status"] = "planned"
            save(name, voyage)
    voyage = load(args.id)
    voyage["status"] = "underway"
    voyage.setdefault("started", today())
    save(args.id, voyage)
    # the porthole goes with the ship: what was on deck belonged to the voyage before
    focus = load_focus()
    if focus.get("voyage") != args.id:
        save("focus", {**focus, "stack": [], "voyage": args.id, "state": "waiting", "note": ""})


def finish(args):
    voyage = load(args.id)
    voyage["status"] = "complete"
    voyage["ended"] = today()
    file_doc(voyage)
    save(args.id, voyage)
    # a sunrise voyage hands back to the one it came before
    if voyage.get("resumes"):
        sail(argparse.Namespace(id=voyage["resumes"]))
        print(f"{voyage['resumes']} is underway again")


# --- the sunrise voyage: the stashes of a moon voyage, gone through in the morning

SHEETS = "logs/moon/stashes"
SHEET_PARTS = ("Problem", "Fix", "Impact", "Cargo", "Demos", "Proof", "Calls", "Pairs", "Closes")


def read_sheets():
    """Each review sheet by its stash's name, with the text of its parts."""
    sheets = {}
    folder = os.path.join(ROOT, SHEETS)
    for file in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
        if not file.endswith(".md"):
            continue
        head, *parts = re.split(r"^## ", open(os.path.join(folder, file), encoding="utf-8").read(), flags=re.M)
        sheet = {"name": head.strip().removeprefix("# ").strip()}
        for part in parts:
            title, _, text = part.partition("\n")
            if title.strip() not in SHEET_PARTS:
                sys.exit(f"{SHEETS}/{file} has a part '{title.strip()}', which is none of {', '.join(SHEET_PARTS)}")
            sheet[title.strip()] = text.strip()
        sheets[sheet["name"]] = sheet
    return sheets


def lines_of(sheet, part):
    """The entries of a part written as a list."""
    return [it[2:].strip() for it in sheet.get(part, "").splitlines() if it.startswith("- ")]


def moon_stashes():
    """The moon stashes of every repository in [STASH_REPOS], as repo, hash, ref and name."""
    found = []
    for repo in STASH_REPOS:
        for line in (git_output(repo, "stash", "list", "--format=%h%x09%gd%x09%gs") or "").splitlines():
            short, ref, message = line.split("\t", 2)
            _, mark, name = message.partition(": moon: ")
            if mark:
                found.append({"repo": repo, "hash": short, "ref": ref, "name": re.sub(r" \(with moon: .*\)$", "", name)})
    return found


def sunrise(args):
    """Charts and sails a sunrise voyage over the moon stashes, in the order named and the rest after."""
    sheets, stashes = read_sheets(), moon_stashes()
    names = [it["name"] for it in stashes]
    paired = {pair for sheet in sheets.values() if sheet["name"] in names for pair in lines_of(sheet, "Pairs")}
    bare = [it for it in dict.fromkeys(names) if it not in sheets and it not in paired]
    if bare:
        sys.exit(f"no review sheet in {SHEETS} for: {', '.join(bare)}")
    unknown = [it for it in args.stash if it not in names or it not in sheets]
    if unknown:
        sys.exit(f"no moon stash with a sheet is named: {', '.join(unknown)}")
    order = list(dict.fromkeys([*args.stash, *(it for it in names if it in sheets and it not in paired)]))
    if not order:
        sys.exit("no moon stash waits")
    name = f"sunrise-{today()}"
    if os.path.exists(path_of(name)):
        sys.exit(f"{name} has already sailed")
    items = []
    for it in order:
        item = {"name": it, "gist": sheets[it].get("Problem", ""), "status": "open"}
        # a bounty the stash settles is deleted with it
        bounty = re.search(r"docs/bounty/[\w/-]+\.md", sheets[it].get("Closes", ""))
        if bounty:
            item["doc"] = bounty.group()
        items.append(item)
    before = next((it for it in load("fleet")["voyages"] if load(it)["status"] == "underway"), None)
    voyage = {"id": name, "name": "Sunrise voyage", "status": "planned", "gist": "The stashes and loose ends of the night's moon voyage.",
              "legs": [{"name": "Moon stashes", "items": items}, {"name": "Follow-ups", "items": []}]}
    if before:
        voyage["resumes"] = before
    save(name, voyage)
    fleet = load("fleet")
    fleet["voyages"].append(name)
    save("fleet", fleet)
    sail(argparse.Namespace(id=name))
    set_level({"kind": "bounty", "name": "Moon stashes", "gist": voyage["gist"], "sweep": [{"name": it, "status": "open"} for it in order]})
    print(f"{name}: {len(order)} stashes")


def settle_stash(name, status):
    """Marks the voyage's item of a stash, underway, done or dropped. A tossed stash leaves its bounty open."""
    voyage_id = current_id()
    voyage = load(voyage_id)
    for item in (it for leg in voyage.get("legs", []) for it in leg["items"]):
        if item["name"] == name:
            item.update(status=status, on=today())
            if status == "done":
                file_doc(item)
        elif status == "underway" and item["status"] == "underway":
            item["status"] = "open"
    save(voyage_id, voyage)


def touched_files():
    """The files changed in the tree of each repository, from the root of the first."""
    found = []
    for repo in STASH_REPOS:
        for path in (git_output(repo, "diff", "HEAD", "--name-only") or "").splitlines():
            found.append(path if repo == "." else f"{repo}/{path}")
    return found


def focus_stash(args):
    """Pops a moon stash and those paired with it, and puts its review sheet on deck."""
    sheet = match(list(read_sheets().values()), args.name, "sheets")
    wanted = [sheet["name"], *lines_of(sheet, "Pairs")]
    popped = [it for it in moon_stashes() if it["name"] in wanted]
    missing = [it for it in wanted if it not in [stash["name"] for stash in popped]]
    if missing:
        sys.exit(f"no moon stash is named: {', '.join(missing)}")
    for repo in STASH_REPOS:
        if git_output(repo, "status", "--porcelain", "--untracked-files=no") != "":
            sys.exit(f"the tree of {repo} is not clean; nothing was popped")
    # the oldest first, so the refs of those still to pop stay as they were read
    for it in reversed(popped):
        if git_output(it["repo"], "stash", "pop", it["ref"]) is None:
            sys.exit(f"{it['name']} did not pop cleanly in {it['repo']}; look at its tree")
        print(f"popped {it['name']} ({it['repo']} {it['hash']})")
    level = {"kind": "item", "name": sheet["name"], "gist": sheet.get("Problem", ""), "body": sheet.get("Fix", ""),
             "impact": lines_of(sheet, "Impact"), "cargo": lines_of(sheet, "Cargo"), "calls": lines_of(sheet, "Calls"),
             "demos": sheet.get("Demos", ""), "proof": sheet.get("Proof", ""), "closes": sheet.get("Closes", ""),
             "stashes": [{"repo": it["repo"], "hash": it["hash"], "name": it["name"]} for it in popped]}
    level = {key: value for key, value in level.items() if value}
    locate(level, touched_files())
    focus = set_level(level)
    for entry in next((it for it in focus["stack"] if it["kind"] == "bounty"), {}).get("sweep", []):
        if entry["name"] == sheet["name"]:
            entry["status"] = "underway"
    save("focus", focus)
    settle_stash(sheet["name"], "underway")
    log_line("item", sheet["name"])
    announce(level, args.say)


def load_replies(moon):
    """What the navigator answered on the page to the moon voyage [moon]."""
    name = f"replies-{moon}"
    given = load(name) if os.path.isfile(path_of(name)) else {"id": moon, "verdicts": {}, "answers": {}, "messages": []}
    given.setdefault("steers", {})
    return given


replies_lock = threading.Lock()


def reply(body):
    """Keeps one reply from the page. Throws ValueError for one that answers nothing on the voyage."""
    name, kind, about, text = (body.get(it) for it in ("moon", "kind", "about", "text"))
    if name not in load("fleet").get("moons", []):
        raise ValueError("no such moon voyage")
    if not isinstance(text, str) or len(text) > LONGEST_REPLY:
        raise ValueError("a reply is text, and not a long one")
    moon = load(name)
    text = text.strip()
    with replies_lock:
        replies = load_replies(name)
        if kind == "verdict" and any(it["name"] == about for it in moon["bounties"]) and text in (*VERDICTS, ""):
            replies["verdicts"][about] = text
        elif kind == "answer" and any(it["id"] == about for it in moon["questions"]):
            replies["answers"][about] = text
        elif kind == "steer" and any(it["name"] == about for it in moon["items"]) and text in (*STEERS, ""):
            replies["steers"][about] = text
        elif kind == "message" and text:
            replies["messages"].append({"at": datetime.datetime.now().isoformat(timespec="minutes"), "text": text})
        else:
            raise ValueError("nothing on the voyage to reply to")
        # an answer taken back is an answer not given
        for given in (replies["verdicts"], replies["answers"]):
            for key in [key for key, value in given.items() if not value]:
                del given[key]
        save(f"replies-{name}", replies)


def work_of(short):
    """The message and diff of a stash or commit a moon voyage names, or `None` for any other."""
    for name in load("fleet").get("moons", []):
        for item in load(name)["items"]:
            if item.get("commit") == short:
                return git_output(item.get("repo", "."), "show", "--no-color", "--no-ext-diff", "--stat", "--patch", "--format=%B", short, "--")
            for stash in item.get("stashes", []):
                if stash["hash"] == short:
                    diff = git_output(stash["repo"], "stash", "show", "--include-untracked", "--no-color", "--no-ext-diff", "--stat", "--patch", short)
                    return None if diff is None else f"moon: {item['name']}\n\n{diff}"
    return None


def git_output(repo, *args):
    """What git prints in [repo], or `None` when it fails."""
    shown = subprocess.run(["git", "-C", os.path.join(ROOT, repo), *args], capture_output=True, text=True, errors="replace")
    return shown.stdout if shown.returncode == 0 else None


# --- the focus: what the porthole shows, as a stack from the parlay down to a question

def now():
    return datetime.datetime.now().isoformat(timespec="seconds")


def load_focus():
    return load("focus") if os.path.isfile(path_of("focus")) else {"stack": [], "seq": 0, "state": "waiting", "note": ""}


def load_events():
    return load("events") if os.path.isfile(path_of("events")) else {"events": []}


def heard_count():
    return load("heard")["count"] if os.path.isfile(path_of("heard")) else 0


def log_line(kind, text, voyage=None):
    """Adds a line of [text] to the voyage log, under [voyage] or the voyage underway."""
    add_to_log({"kind": kind, "text": text}, voyage)


def body_of(args):
    """The markdown of --body, read from the input when it is `-`."""
    if getattr(args, "body", None) == "-":
        return sys.stdin.read().strip()
    return getattr(args, "body", None) or ""


def load_config():
    """The navigator's settings from the page: `voice`, whether a new level is spoken aloud."""
    return load("config") if os.path.isfile(path_of("config")) else {"voice": False}


# the ear of voice mode, voice.py, and where the replies it plays are written
EAR = "http://127.0.0.1:8766"
SPOKEN_DIR = os.path.join(DATA, "voice")
SPOKEN_KEPT = 20


def ask_ear(path, body=None):
    """What the ear answers at [path], or `None` when it is not running."""
    try:
        request = urllib.request.Request(EAR + path, data=body, method="GET" if body is None else "POST")
        return json.loads(urllib.request.urlopen(request, timeout=30).read())
    except (OSError, ValueError):
        return None


def say_on_page(text, about=None):
    """Writes [text] as speech for the page to play, keeping the last [SPOKEN_KEPT] lines. A line [about] a level
    is a reply in its exchange."""
    spoken = load("spoken") if os.path.isfile(path_of("spoken")) else {"lines": []}
    seq = (spoken["lines"][-1]["seq"] if spoken["lines"] else 0) + 1
    os.makedirs(SPOKEN_DIR, exist_ok=True)
    wav = f"{seq}.wav"
    subprocess.run([os.path.join(ROOT, "tools/bonvoya/voiceSay.py"), text, os.path.join(SPOKEN_DIR, wav)], check=True)
    spoken["lines"].append({"seq": seq, "at": now(), "text": text, "wav": wav, "about": about})
    for old in spoken["lines"][:-SPOKEN_KEPT]:
        path = os.path.join(SPOKEN_DIR, old["wav"])
        if os.path.isfile(path):
            os.remove(path)
    spoken["lines"] = spoken["lines"][-SPOKEN_KEPT:]
    save("spoken", spoken)


def say(args):
    """Replies in the exchange of the level on deck, spoken by the page while voice mode is on."""
    top = (load_focus()["stack"] or [None])[-1]
    say_on_page(args.text, top["id"] if top else None)


def speak(text):
    """Says [text] through the page while voice mode is on, so its echo is cancelled; else through Kokoro, or in
    silence when no one is listening."""
    if (ask_ear("/state") or {}).get("live"):
        return say_on_page(text)
    try:
        pipe = os.open(VOICE, os.O_WRONLY | os.O_NONBLOCK)
    except OSError:
        return
    with os.fdopen(pipe, "w") as file:
        file.write(text + "\n")


def announce(level, say=None):
    """Speaks what is now on deck, when the navigator has the voice on."""
    if not load_config().get("voice"):
        return
    name = re.sub(r"[`*_\[\]]|\(.*?\)", "", level["name"])
    speak(say or f"{'Side quest' if level.get('side') else LABELS[level['kind']]} on deck: {name}.")


def locate(level, paths=()):
    """Marks where [level] lies in the realm: the files of [paths], or else those its text links to."""
    where = [it for it in dict.fromkeys(paths) if it in realm.geography()["places"]]
    where = where or realm.places_in(json.dumps([level.get(it) for it in ("gist", "body", "cargo", "impact", "questions", "calls")], ensure_ascii=False))
    for key, value in (("where", where), ("track", realm.track_of(where))):
        level.pop(key, None)
        if value:
            level[key] = value


def focus_where(args):
    """Marks where what is on deck lies, by the files it touches."""
    known = realm.geography()["places"]
    lost = [it for it in args.path if it not in known]
    if lost:
        sys.exit(f"not on the map: {', '.join(lost)}")
    focus = load_focus()
    if not focus["stack"]:
        sys.exit("the focus is empty")
    locate(focus["stack"][-1], args.path)
    save("focus", focus)


def set_level(level):
    """Puts [level] on the focus, in place of those as deep or deeper, and waits on the navigator."""
    if "where" not in level:
        locate(level)
    focus = load_focus()
    focus["seq"] += 1
    level["id"] = f"{level['kind']}-{focus['seq']}"
    depth = DEPTHS[level["kind"]]
    focus["stack"] = [it for it in focus["stack"] if DEPTHS[it["kind"]] < depth] + [level]
    focus["voyage"] = focus.get("voyage") or current_id()
    focus.update(state="waiting", note="", at=now())
    save("focus", focus)
    return focus


def voyage_item(name):
    """The item of the voyage underway named [name], or `None`."""
    voyage = load(current_id())
    items = [item for leg in voyage.get("legs", []) for item in leg["items"]]
    exact = [it for it in items if it["name"].lower() == name.lower()]
    return (exact or [it for it in items if name.lower() in it["name"].lower()] or [None])[0]


def focus_show(args):
    focus = load_focus()
    for level in focus["stack"]:
        print(f"{'  ' * DEPTHS[level['kind']]}{level['kind']} {level['id']}: {level['name']}")
    print(f"{focus['state']}{': ' + focus['note'] if focus['note'] else ''}")


def focus_parlay(args):
    focus = load_focus()
    focus["voyage"] = current_id()
    save("focus", focus)
    level = {"kind": "parlay", "name": args.name, "body": body_of(args), "bounties": args.bounty}
    announce(set_level({key: value for key, value in level.items() if value or key in ("kind", "name")})["stack"][-1], args.say)


def focus_bounty(args):
    """Focuses a bounty, taking its gist, document and links from the voyage's item of that name."""
    item = voyage_item(args.name) or {}
    level = {"kind": "bounty", "name": item.get("name", args.name), "gist": args.gist or item.get("gist", ""),
             "body": body_of(args), "sweep": [{"name": it, "status": "open"} for it in args.sweep]}
    doc = args.doc or item.get("doc")
    if doc:
        level["doc"] = doc
    if item.get("links"):
        level["links"] = item["links"]
    set_level(level)
    announce(level, args.say)
    log_line("bounty", level["name"])
    if item and item["status"] == "open":
        voyage_id = current_id()
        voyage = load(voyage_id)
        for other in (it for leg in voyage.get("legs", []) for it in leg["items"]):
            if other["name"] == item["name"]:
                other.update(status="underway", on=today())
            elif other["status"] == "underway":
                other["status"] = "open"
        save(voyage_id, voyage)


def focus_item(args):
    """Focuses an item of the sweep, or a side quest, and marks it underway in the bounty's sweep."""
    links = [{"name": name, "path": path} for name, path in args.link]
    if any(not it["path"].startswith("/") for it in links):
        sys.exit("a link's path starts at the site's root, as /galaxy-foundry")
    level = {"kind": "item", "name": args.name, "gist": args.gist or "", "body": body_of(args), "cargo": args.cargo,
             "impact": args.impact, "questions": args.ask, "links": links, "steps": args.step, "side": args.side}
    focus = set_level({key: value for key, value in level.items() if value or key in ("kind", "name")})
    log_line("side quest" if args.side else "item", args.name)
    announce(focus["stack"][-1], getattr(args, "say", None))
    bounty = next((it for it in focus["stack"] if it["kind"] == "bounty"), None)
    for entry in (bounty or {}).get("sweep", []):
        if entry["name"].lower() == args.name.lower():
            entry["status"] = "underway"
    save("focus", focus)


def focus_ask(args):
    options = []
    for option in args.option:
        label, _, detail = option.partition(": ")
        options.append({"label": label, "detail": detail})
    level = {"kind": "choice", "name": args.text, "body": body_of(args), "options": options}
    if args.recommend is not None:
        if not 0 < args.recommend <= len(options):
            sys.exit(f"--recommend names an option from 1 to {len(options)}")
        level["recommended"] = args.recommend - 1
    set_level(level)
    announce(level, args.say)
    log_line("asked", args.text)


def last_flags(roll_id, version):
    """The flags of the latest Submit on [version] of the roll [roll_id]."""
    flagged = [it for it in load_events()["events"] if it["about"] == roll_id and it["kind"] == "flags" and it.get("version") == version]
    return flagged[-1].get("flags", []) if flagged else []


def focus_roll(args):
    """Puts a section of documentation up for flags, or its next version when it is up already."""
    text = open(args.file, encoding="utf-8").read().strip() if args.file != "-" else sys.stdin.read().strip()
    focus = load_focus()
    top = focus["stack"][-1] if focus["stack"] else None
    if top and top["kind"] == "wording" and top["name"] == args.title:
        # the flags of each round, the first having made the second version
        top["rounds"].append(last_flags(top["id"], len(top["versions"])))
        top["versions"].append(text)
        focus.update(state="waiting", note="", at=now())
        save("focus", focus)
        log_line("roll", f"{args.title} v{len(top['versions'])}")
        announce(top, args.say or f"Version {len(top['versions'])} of {args.title} is up.")
        print(f"{top['id']} v{len(top['versions'])}")
        return
    level = {"kind": "wording", "name": args.title, "versions": [text], "rounds": []}
    if args.source:
        level["source"] = args.source
    focus = set_level(level)
    log_line("roll", f"{args.title} v1")
    announce(level, args.say)
    print(f"{focus['stack'][-1]['id']} v1")


def focus_pop(args):
    """Takes the deepest level off the focus; with --done, its sweep entry is marked done."""
    focus = load_focus()
    if not focus["stack"]:
        sys.exit("the focus is empty")
    level = focus["stack"].pop()
    if args.toss and "stashes" not in level:
        sys.exit("only a moon stash is tossed")
    if (args.done or args.toss) and level["kind"] == "item":
        bounty = next((it for it in focus["stack"] if it["kind"] == "bounty"), None)
        status = "dropped" if args.toss else "done"
        for entry in (bounty or {}).get("sweep", []):
            if entry["name"].lower() == level["name"].lower():
                entry["status"] = status
        if "stashes" in level:
            settle_stash(level["name"], status)
        if bounty is not None:
            bounty["wake"] = {"name": level["name"]}
            fill_wake(bounty["wake"], args)
        log_line("tossed" if args.toss else "swept", level["name"])
    focus.update(state="waiting", note="", at=now())
    save("focus", focus)


def fill_wake(wake, args):
    """Sets what [args] give of the wake: the summary, demos, commit, delta, calls, follow-ups and moon quests."""
    if args.summary:
        wake["summary"] = body_of(argparse.Namespace(body=args.summary))
    if args.demo:
        if any(not path.startswith("/") for _, path in args.demo):
            sys.exit("a demo's path starts at the site's root, as /galaxy-foundry")
        wake["demos"] = [{"name": name, "path": path} for name, path in args.demo]
    for key in ("commit", "delta"):
        if getattr(args, key):
            wake[key] = getattr(args, key)
    for key, values in (("calls", args.call), ("follows", args.follow), ("quests", args.quest)):
        if values:
            wake[key] = values


def focus_wake(args):
    """Amends the wake of the last item swept, as after a follow-up edit."""
    focus = load_focus()
    bounty = next((it for it in focus["stack"] if it["kind"] == "bounty"), None)
    if not bounty or "wake" not in bounty:
        sys.exit("no item has been swept on this bounty")
    fill_wake(bounty["wake"], args)
    save("focus", focus)


def focus_review(args):
    """Stages a review of the last item swept, from its wake, over what is on deck."""
    focus = load_focus()
    bounty = next((it for it in focus["stack"] if it["kind"] == "bounty"), None)
    wake = (bounty or {}).get("wake")
    if not wake:
        sys.exit("no item has been swept on this bounty")
    level = {"kind": "review", "name": f"Review: {wake['name']}", "wake": wake, "body": body_of(args)}
    # a review opens over the item on deck, and closes back to it
    focus["seq"] += 1
    level["id"] = f"review-{focus['seq']}"
    focus["stack"] = [it for it in focus["stack"] if it["kind"] != "review"] + [level]
    focus.update(state="waiting", note="", at=now())
    save("focus", focus)
    log_line("review", wake["name"])
    announce(level, args.say)


def focus_clear(args):
    save("focus", {"stack": [], "seq": load_focus()["seq"], "state": "waiting", "note": ""})


def focus_note(args):
    """Tells the porthole what the agent is doing."""
    focus = load_focus()
    focus.update(state="working", note=args.text, at=now())
    save("focus", focus)


events_lock = threading.Lock()


def take_event(body):
    """Keeps one event from the page. Throws ValueError for one about nothing on the focus."""
    kind, about, text = body.get("kind"), body.get("about", ""), body.get("text", "")
    if kind not in EVENT_KINDS or not isinstance(text, str) or len(text) > LONGEST_REPLY:
        raise ValueError("no such event")
    focus = load_focus()
    level = next((it for it in focus["stack"] if it["id"] == about), None)
    if not level and kind != "voice":
        raise ValueError("nothing on the focus to answer")
    event = {"at": now(), "kind": kind, "about": about, "text": text.strip()}
    if kind == "revisit" and level["kind"] != "bounty":
        raise ValueError("a revisit is of the bounty's wake")
    if kind == "flags":
        flags = body.get("flags")
        if level["kind"] != "wording" or not isinstance(flags, list) or not flags or len(flags) > 50:
            raise ValueError("flags are for a roll")
        if any(not isinstance(it, dict) or not isinstance(it.get("text"), str) or not isinstance(it.get("reason", ""), str) for it in flags):
            raise ValueError("a flag is text and a reason")
        event["flags"] = [{"text": it["text"][:LONGEST_REPLY], "reason": it.get("reason", "")[:LONGEST_REPLY].strip()} for it in flags]
        event["version"] = len(level["versions"])
    with events_lock:
        events = load_events()
        event["seq"] = len(events["events"]) + 1
        events["events"].append(event)
        save("events", events)
        log_line("navigator", logged_as(event, level), focus.get("voyage"))


def logged_as(event, level):
    """An event as the voyage log tells it."""
    name = level["name"] if level else ""
    if event["kind"] == "greenlight":
        return f"greenlit {name}"
    if event["kind"] == "flags":
        return f"flagged {len(event['flags'])} in {name} v{event['version']}"
    if event["kind"] == "settle":
        return f"settled {name}"
    if event["kind"] == "revisit":
        return f"revisit {level.get('wake', {}).get('name', name)}"
    if event["kind"] == "answer":
        return f"answered {name}: {event['text'][:80]}"
    if event["kind"] == "voice":
        return f"said: {event['text'][:80]}"
    return f"word: {event['text'][:80]}"


def take_config(body):
    """Keeps the navigator's settings from the page. Throws ValueError for one it does not know."""
    if set(body) != {"voice"} or not isinstance(body["voice"], bool):
        raise ValueError("no such setting")
    config = load_config()
    config.update(body)
    save("config", config)


def describe(event, levels):
    """One event as the agent reads it."""
    level = levels.get(event["about"])
    head = f"{event['kind']} {event['about']}".strip() + (f" ({level['name']})" if level else "")
    if event["kind"] == "flags":
        flags = "".join(f"\n  {i}. \"{it['text']}\"" + (f" — {it['reason']}" if it["reason"] else "") for i, it in enumerate(event["flags"], 1))
        return f"{head} on v{event['version']}{': ' + event['text'] if event['text'] else ''}{flags}"
    return f"{head}{': ' + event['text'] if event['text'] else ''}"


def await_events(args):
    """Waits for what the navigator sends from the page, prints it, and tells the porthole the agent is on it."""
    while True:
        events = load_events()["events"]
        count = heard_count()
        if len(events) > count:
            break
        time.sleep(AWAIT_POLL_S)
    focus = load_focus()
    levels = {it["id"]: it for it in focus["stack"]}
    for event in events[count:]:
        print(describe(event, levels))
    save("heard", {"count": len(events)})
    focus.update(state="working", note="", at=now())
    save("focus", focus)


realm_lock = threading.Lock()


def refresh_realm():
    """Draws the map again when it is older than [REALM_FRESH_S]. One that cannot be drawn leaves the last in place."""
    with realm_lock:
        path = path_of("realm")
        if os.path.isfile(path) and time.time() - os.path.getmtime(path) < REALM_FRESH_S:
            return
        # run afresh, so a change to realm.py is drawn without a restart
        drawn = subprocess.run([sys.executable, "-B", realm.__file__, "build"], capture_output=True, text=True)
        if drawn.returncode:
            print(f"the realm was not drawn: {drawn.stderr}", file=sys.stderr)


class Harbor(http.server.SimpleHTTPRequestHandler):
    """Serves the folders of [SERVED] under the repository root, without dotfiles."""
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map,
                      ".md": "text/plain; charset=utf-8", ".py": "text/plain; charset=utf-8"}

    def send_head(self):
        path = urllib.parse.unquote(urllib.parse.urlparse(self.path).path)
        parts = [it for it in path.split("/") if it]
        if not parts:
            return self.redirect("/tools/bonvoya/")
        if parts[0] == "labs" and len(parts) == 2:
            labs = [it for it in load("fleet")["labs"] if it["id"] == parts[1]]
            return self.redirect("/" + labs[0]["path"]) if labs else self.send_error(404)
        if parts[0] == "work" and len(parts) == 2:
            return self.send_work(parts[1])
        if parts[:2] in (["docs", "bounty"], ["logs", "bounty"]) and not any(it.startswith(".") for it in parts):
            return self.send_bounty(parts)
        # the site's icons, for the kinds of impact
        is_icon = parts[:2] == ["www", "icon"]
        if (parts[0] not in SERVED and not is_icon) or any(it.startswith(".") for it in parts):
            return self.send_error(404)
        if parts == ["logs", "bonvoya", "realm.js"]:
            refresh_realm()
        return super().send_head()

    def send_bounty(self, parts):
        """Sends a bounty from wherever it is kept, or as git last held it, and a picture of one from its path."""
        if not parts[-1].endswith(".md"):
            return super().send_head()
        found = bounty_file(parts[-1])
        if found:
            self.path = "/" + urllib.parse.quote(found)
            return super().send_head()
        text = past_bounty(parts[-1])
        if text is None:
            return self.send_error(404)
        body = text.encode()
        self.send_response(200)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        return io.BytesIO(body)

    def translate_path(self, path):
        """The file a path names, the charts coming from [DATA] when it is not their usual place."""
        served = super().translate_path(path)
        charts = os.path.join(ROOT, "logs/bonvoya")
        if DATA != charts and served.startswith(charts + os.sep):
            return os.path.join(DATA, os.path.relpath(served, charts))
        return served

    def do_POST(self):
        """Takes a reply from the page itself. Another site's page is turned away: the agent acts on what is kept here."""
        host = self.headers.get("Host", "")
        is_ours = host in (f"{name}:{self.server.server_port}" for name in ("bonvoya.localhost", "127.0.0.1", "localhost"))
        if not is_ours or self.headers.get("Origin") != f"http://{host}":
            return self.send_error(403)
        if self.path.startswith("/voice/"):
            return self.pass_to_ear()
        if self.headers.get_content_type() != "application/json":
            return self.send_error(403)
        if self.path not in ("/replies", "/events", "/config"):
            return self.send_error(404)
        try:
            length = int(self.headers.get("Content-Length", 0))
            if not 0 < length <= LONGEST_REPLY * 8:
                raise ValueError("the reply is empty or too long")
            body = json.loads(self.rfile.read(length))
            if not isinstance(body, dict):
                raise ValueError("a reply is an object")
            {"/events": take_event, "/config": take_config}.get(self.path, reply)(body)
        except ValueError as error:
            return self.send_error(400, str(error))
        self.send_response(204)
        self.end_headers()

    def pass_to_ear(self):
        """Hands the page's audio, or a word of voice mode, to the ear, and keeps the turn it finishes as an event."""
        url = urllib.parse.urlparse(self.path)
        about = urllib.parse.parse_qs(url.query).get("about", [""])[0]
        if url.path not in ("/voice/hear", "/voice/open", "/voice/follow", "/voice/drop", "/voice/stop"):
            return self.send_error(404)
        length = int(self.headers.get("Content-Length", 0))
        if length > RATE_BYTES * 10:
            return self.send_error(400, "too much audio at once")
        state = ask_ear(url.path[len("/voice"):], self.rfile.read(length) if length else b"")
        if state is None:
            return self.send_error(503, "the ear is not running")
        if state.get("sent"):
            text = state["sent"][:LONGEST_REPLY]
            if state.get("sentKind") == "greenlight":
                # a spoken greenlight carries its words, and a bare one none
                try:
                    take_event({"kind": "greenlight", "about": about, "text": "" if text == "greenlight" else text})
                except ValueError:
                    # nothing on deck to greenlight: it reaches the agent as words
                    take_event({"kind": "voice", "about": about, "text": text})
            else:
                take_event({"kind": "voice", "about": about, "text": text})
        body = json.dumps(state).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def send_work(self, short):
        shown = work_of(short)
        if shown is None:
            return self.send_error(404)
        return self.send_text(shown)

    def send_text(self, text):
        body = text.encode()
        self.send_response(200)
        self.send_header("Content-Type", "text/plain; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        return io.BytesIO(body)

    def redirect(self, location):
        self.send_response(302)
        self.send_header("Location", location)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def end_headers(self):
        self.send_header("Cache-Control", "no-cache")
        super().end_headers()

    def log_message(self, *args):
        pass


def serve(args):
    try:
        server = http.server.ThreadingHTTPServer(("127.0.0.1", args.port), functools.partial(Harbor, directory=ROOT))
    except OSError:
        sys.exit(f"port {args.port} is taken; the harbor may already be open at http://bonvoya.localhost:{args.port}/")
    print(f"http://bonvoya.localhost:{args.port}/", flush=True)
    server.serve_forever()


def main():
    parser = argparse.ArgumentParser(description="Charts voyages for the bonvoya page, and serves it with the labs.")
    commands = parser.add_subparsers(dest="command", required=True)

    def command(name, run, help):
        sub = commands.add_parser(name, help=help)
        sub.set_defaults(run=run)
        return sub

    command("show", show, "list the voyages, or one voyage's items").add_argument("voyage", nargs="?")
    for status in STATUSES:
        sub = command(status, mark, f"mark an item {status}; part of its name is enough")
        sub.add_argument("item")
        sub.add_argument("note", nargs="?")
        sub.add_argument("-v", "--voyage", help="defaults to the voyage underway")
    sub = command("add", add, "add an item to a leg")
    for name in ("leg", "item", "gist"):
        sub.add_argument(name)
    sub.add_argument("--doc", help="path from the repository root")
    sub.add_argument("-v", "--voyage")
    sub = command("link", link, "link an item to a page of the site that shows it")
    for name in ("item", "name", "path"):
        sub.add_argument(name)
    sub.add_argument("-v", "--voyage")
    sub = command("porthole", porthole, "show a side quest in the porthole, or --clear it")
    sub.add_argument("name", nargs="?")
    sub.add_argument("gist", nargs="?")
    sub.add_argument("--link", nargs=2, action="append", default=[], metavar=("NAME", "PATH"))
    sub.add_argument("--step", action="append", default=[], help="a step to reproduce it; repeat for each")
    sub.add_argument("--clear", action="store_true")
    sub = command("leg", leg, "add a leg that follows a trade route")
    sub.add_argument("name")
    sub.add_argument("route")
    sub.add_argument("-v", "--voyage")
    sub = command("new", new, "plan a voyage")
    for name in ("id", "name", "gist"):
        sub.add_argument(name)
    sub.add_argument("routes", nargs="+")
    sub.add_argument("--doc", help="path from the repository root")
    sub = command("log", log, "add a line to the voyage log; completing an item or voyage adds its own")
    sub.add_argument("kind", choices=("added", "completed"))
    sub.add_argument("bounties", nargs="+", help="bounty names, as in docs/bounty")
    command("sail", sail, "make a voyage the one underway").add_argument("id")
    command("finish", finish, "mark a voyage complete").add_argument("id")
    command("sunrise", sunrise, "chart and sail a voyage over the moon stashes").add_argument(
        "stash", nargs="*", help="stash names in the order to take them; the rest follow")
    sub = command("focus", focus_show, "show the focus, or set a level of it")
    levels = sub.add_subparsers(dest="level")

    def level(name, run, help):
        part = levels.add_parser(name, help=help)
        part.set_defaults(run=run)
        return part

    part = level("parlay", focus_parlay, "the talk at the outset: what we are deciding")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    part.add_argument("name")
    part.add_argument("--body", help="markdown, or - to read it from the input")
    part.add_argument("--bounty", action="append", default=[], help="an open bounty, in the order the agent recommends; the first is what a greenlight sails")
    part = level("bounty", focus_bounty, "a bounty; its gist and document come from the voyage's item of that name")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    part.add_argument("name")
    part.add_argument("--gist")
    part.add_argument("--doc", help="path from the repository root")
    part.add_argument("--body", help="markdown, or - to read it from the input")
    part.add_argument("--sweep", action="append", default=[], help="an item of the sweep; repeat for each")
    part = level("item", focus_item, "an item of the sweep, or a side quest with --side")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    part.add_argument("name")
    part.add_argument("--gist")
    part.add_argument("--body", help="markdown, or - to read it from the input")
    part.add_argument("--cargo", action="append", default=[])
    part.add_argument("--impact", action="append", default=[])
    part.add_argument("--ask", action="append", default=[], help="a question to settle, in markdown")
    part.add_argument("--link", nargs=2, action="append", default=[], metavar=("NAME", "PATH"))
    part.add_argument("--step", action="append", default=[], help="a step to reproduce it")
    part.add_argument("--side", action="store_true")
    part = level("stash", focus_stash, "pop a moon stash, with those paired with it, and put its review sheet on deck")
    part.add_argument("name")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    part = level("ask", focus_ask, "a question of its own, with options to choose from")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    part.add_argument("text")
    part.add_argument("--body", help="markdown, or - to read it from the input")
    part.add_argument("--option", action="append", default=[], help="Label: what it means")
    part.add_argument("--recommend", type=int, help="the number of the option recommended")
    part = level("roll", focus_roll, "a section of documentation to flag, or its next version")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    part.add_argument("title")
    part.add_argument("file", help="the markdown, or - to read it from the input")
    part.add_argument("--source", help="the file it will be carried back to")
    def wake_arguments(part):
        part.add_argument("--summary", help="what the item did, in markdown, or - to read it from the input")
        part.add_argument("--demo", nargs=2, action="append", default=[], metavar=("NAME", "PATH"))
        part.add_argument("--commit", help="the commit name for the navigator")
        part.add_argument("--delta", help="the change in size since the last commit")
        part.add_argument("--call", action="append", default=[], help="a call made where the shape was uncertain")
        part.add_argument("--follow", action="append", default=[], help="a bounty or note it spawned")
        part.add_argument("--quest", action="append", default=[], help="a moon quest it queued, as 'Walks: Guest venue onboarding'")

    part = level("pop", focus_pop, "take off the deepest level; --done sweeps an item and leaves its wake")
    part.add_argument("--done", action="store_true", help="the item is swept")
    part.add_argument("--toss", action="store_true", help="the moon stash on deck is tossed; the agent restores the tree")
    wake_arguments(part)
    wake_arguments(level("wake", focus_wake, "amend the wake of the last item swept"))
    part = level("review", focus_review, "stage a review of the last item swept, when the navigator asks to revisit it")
    part.add_argument("--body", help="markdown, or - to read it from the input")
    part.add_argument("--say", help="what to speak when the voice is on, in place of the usual line")
    level("where", focus_where, "mark where what is on deck lies in the realm").add_argument("path", nargs="+", help="a file it touches")
    level("clear", focus_clear, "empty the focus")
    level("note", focus_note, "say what the agent is doing").add_argument("text")
    command("await", await_events, "wait for the navigator's next word from the page")
    command("say", say, "reply in the porthole's exchange, played aloud while voice mode is on").add_argument("text")
    command("serve", serve, "serve the page and the labs").add_argument("--port", type=int, default=PORT)
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
