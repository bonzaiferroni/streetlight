#!/usr/bin/env python3
"""Charts voyages for the bonvoya page, and serves it with the labs. Run with no arguments for usage."""
import argparse
import datetime
import functools
import http.server
import io
import json
import os
import re
import subprocess
import sys
import threading
import urllib.parse

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../.."))
DATA = os.path.join(ROOT, "logs/bonvoya")
PORT = 8765
SERVED = ("tools", "logs", "data")
RESERVED = ("fleet", "log", "porthole")
MOON_FILES = ("moon-", "replies-")
VERDICTS = ("keep", "toss")
LONGEST_REPLY = 4000
STATUSES = ("open", "underway", "partial", "done", "dropped")


def path_of(name):
    return os.path.join(DATA, f"{name}.js")


def load(name):
    """The object a data file hands to its call, as `voyage({...});`."""
    if not os.path.isfile(path_of(name)):
        sys.exit(f"no such chart: {name}")
    text = open(path_of(name), encoding="utf-8").read()
    return json.loads(text[text.index("(") + 1:text.rindex(")")])


def save(name, value):
    call = name if name in RESERVED else name.split("-")[0] if name.startswith(MOON_FILES) else "voyage"
    body = json.dumps(value, indent=2, ensure_ascii=False)
    draft = path_of(name) + ".tmp"
    with open(draft, "w", encoding="utf-8") as file:
        file.write(f"{call}({body});\n")
    os.replace(draft, path_of(name))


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


def file_doc(record):
    """Moves the bounty document of an item or voyage into `complete` once it is settled, and back out if it is reopened."""
    doc = record.get("doc", "")
    if not doc.startswith("logs/bounty/"):
        return
    folder = "logs/bounty/complete" if record["status"] in ("done", "dropped", "complete") else "logs/bounty"
    filed = f"{folder}/{os.path.basename(doc)}"
    if filed == doc:
        return
    if os.path.exists(os.path.join(ROOT, filed)):
        sys.exit(f"{filed} already exists; nothing was marked")
    os.rename(os.path.join(ROOT, doc), os.path.join(ROOT, filed))
    record["doc"] = filed
    log_bounties("completed" if folder.endswith("complete") else "reopened", [filed])


def log_bounties(kind, docs):
    """Adds a line to the voyage log that names the bounties of [docs], `kind` being `added` or `completed`."""
    entries = load("log") if os.path.isfile(path_of("log")) else []
    names = [os.path.splitext(os.path.basename(doc))[0] for doc in docs]
    entries.append({"at": datetime.datetime.now().isoformat(timespec="minutes"), "kind": kind, "bounties": names})
    save("log", entries)
    print(f"logged: {kind} {', '.join(names)}")


def log(args):
    for name in args.bounties:
        if not any(os.path.isfile(os.path.join(ROOT, folder, f"{name}.md")) for folder in ("logs/bounty", "logs/bounty/complete")):
            sys.exit(f"no bounty '{name}' in logs/bounty; nothing was logged")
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
    """Shows a side quest in the porthole, in place of the item underway, until it is cleared."""
    if args.clear:
        save("porthole", None)
        return
    if not args.name or not args.gist:
        sys.exit("the porthole needs a name and a gist, or --clear")
    links = [{"name": name, "path": path} for name, path in args.link]
    if any(not it["path"].startswith("/") for it in links):
        sys.exit("a link's path starts at the site's root, as /galaxy-foundry")
    save("porthole", {"name": args.name, "gist": args.gist, "links": links, "steps": args.step})


def check_port(port):
    ports = [it["id"] for it in load("fleet")["ports"]]
    if port not in ports:
        sys.exit(f"no port '{port}': {', '.join(ports)}")


def leg(args):
    check_port(args.port)
    name = args.voyage or current_id()
    voyage = load(name)
    voyage.setdefault("legs", []).append({"name": args.name, "port": args.port, "items": []})
    save(name, voyage)


def new(args):
    if not re.fullmatch(r"[a-z0-9-]+", args.id) or args.id in RESERVED or args.id.startswith(MOON_FILES) or os.path.exists(path_of(args.id)):
        sys.exit(f"'{args.id}' is taken, or is not lowercase letters, digits and dashes")
    for port in args.ports:
        check_port(port)
    fleet = load("fleet")
    voyage = {"id": args.id, "name": args.name, "status": "planned", "gist": args.gist, "ports": args.ports, "legs": []}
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


def finish(args):
    voyage = load(args.id)
    voyage["status"] = "complete"
    voyage["ended"] = today()
    file_doc(voyage)
    save(args.id, voyage)


def load_replies(moon):
    """What the navigator answered on the page to the moon voyage [moon]."""
    name = f"replies-{moon}"
    return load(name) if os.path.isfile(path_of(name)) else {"id": moon, "verdicts": {}, "answers": {}, "messages": []}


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
        if parts[0] not in SERVED or any(it.startswith(".") for it in parts):
            return self.send_error(404)
        return super().send_head()

    def do_POST(self):
        """Takes a reply from the page itself. Another site's page is turned away: the agent acts on what is kept here."""
        host = self.headers.get("Host", "")
        is_ours = host in (f"127.0.0.1:{self.server.server_port}", f"localhost:{self.server.server_port}")
        if not is_ours or self.headers.get("Origin") != f"http://{host}" or self.headers.get_content_type() != "application/json":
            return self.send_error(403)
        if self.path != "/replies":
            return self.send_error(404)
        try:
            length = int(self.headers.get("Content-Length", 0))
            if not 0 < length <= LONGEST_REPLY * 8:
                raise ValueError("the reply is empty or too long")
            body = json.loads(self.rfile.read(length))
            if not isinstance(body, dict):
                raise ValueError("a reply is an object")
            reply(body)
        except ValueError as error:
            return self.send_error(400, str(error))
        self.send_response(204)
        self.end_headers()

    def send_work(self, short):
        shown = work_of(short)
        if shown is None:
            return self.send_error(404)
        body = shown.encode()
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
        sys.exit(f"port {args.port} is taken; the harbor may already be open at http://127.0.0.1:{args.port}/")
    print(f"http://127.0.0.1:{args.port}/", flush=True)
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
    sub = command("leg", leg, "add a leg that calls at a port")
    sub.add_argument("name")
    sub.add_argument("port")
    sub.add_argument("-v", "--voyage")
    sub = command("new", new, "plan a voyage")
    for name in ("id", "name", "gist"):
        sub.add_argument(name)
    sub.add_argument("ports", nargs="+")
    sub.add_argument("--doc", help="path from the repository root")
    sub = command("log", log, "add a line to the voyage log; completing an item or voyage adds its own")
    sub.add_argument("kind", choices=("added", "completed"))
    sub.add_argument("bounties", nargs="+", help="bounty names, as in logs/bounty")
    command("sail", sail, "make a voyage the one underway").add_argument("id")
    command("finish", finish, "mark a voyage complete").add_argument("id")
    command("serve", serve, "serve the page and the labs").add_argument("--port", type=int, default=PORT)
    args = parser.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
