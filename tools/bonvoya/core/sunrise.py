"""The sunrise voyage: the stashes of a moon voyage, gone through in the morning."""
import os
import re

from core import focus, store, voyages
from core.repos import STASH_REPOS, git, is_clean, moon_stashes, touched_files
from core.store import ROOT, Astray

SHEETS = "logs/moon/stashes"
PARTS = ("Problem", "Fix", "Impact", "Cargo", "Demos", "Proof", "Calls", "Pairs", "Closes")
# the parts written as a list, an entry to a line
LISTS = ("Impact", "Cargo", "Calls", "Pairs")


def read_sheets():
    """Each review sheet by its stash's name, with the text or the entries of its parts."""
    sheets = {}
    folder = os.path.join(ROOT, SHEETS)
    for file in sorted(os.listdir(folder)) if os.path.isdir(folder) else []:
        if not file.endswith(".md"):
            continue
        with open(os.path.join(folder, file), encoding="utf-8") as page:
            head, *parts = re.split(r"^## ", page.read(), flags=re.M)
        sheet = {"name": head.strip().removeprefix("# ").strip(), **{part: [] if part in LISTS else "" for part in PARTS}}
        for part in parts:
            title, _, text = part.partition("\n")
            title = title.strip()
            if title not in PARTS:
                raise Astray(f"{SHEETS}/{file} has a part '{title}', which is none of {', '.join(PARTS)}")
            sheet[title] = [it[2:].strip() for it in text.splitlines() if it.startswith("- ")] if title in LISTS else text.strip()
        sheets[sheet["name"]] = sheet
    return sheets


def item_of(sheet):
    """The voyage's item of a stash. A bounty its sheet closes is deleted with it."""
    closed = re.search(r"docs/bounty/[\w/-]+\.md", sheet["Closes"])
    return {"name": sheet["name"], "gist": sheet["Problem"], "status": "open", **({"doc": closed.group()} if closed else {})}


def sunrise(stash=()):
    """Charts and sails a voyage over the moon stashes, those of [stash] first and the rest after."""
    sheets, names = read_sheets(), [it["name"] for it in moon_stashes()]
    paired = {pair for name, sheet in sheets.items() if name in names for pair in sheet["Pairs"]}
    bare = [it for it in dict.fromkeys(names) if it not in sheets and it not in paired]
    if bare:
        raise Astray(f"no review sheet in {SHEETS} for: {', '.join(bare)}")
    waiting = [it for it in names if it in sheets]
    unknown = [it for it in stash if it not in waiting]
    if unknown:
        raise Astray(f"no moon stash with a sheet is named: {', '.join(unknown)}")
    order = list(dict.fromkeys([*stash, *(it for it in waiting if it not in paired)]))
    if not order:
        raise Astray("no moon stash waits")
    id = f"sunrise-{store.today()}"
    if store.exists(id):
        raise Astray(f"{id} has already sailed")
    voyage = {"id": id, "name": "Sunrise voyage", "status": "planned", "gist": "The stashes and loose ends of the night's moon voyage.",
              "legs": [{"name": "Moon stashes", "items": [item_of(sheets[it]) for it in order]}, {"name": "Follow-ups", "items": []}]}
    before = voyages.underway()
    if before:
        voyage["resumes"] = before
    voyages.launch(voyage)
    voyages.sail(id)
    focus.put({"kind": "bounty", "name": "Moon stashes", "gist": voyage["gist"], "sweep": [{"name": it, "status": "open"} for it in order]}, None)
    print(f"{id}: {len(order)} stashes")


def focus_stash(name, say=None):
    """Pops a moon stash and those paired with it, and puts its review sheet on deck."""
    sheet = voyages.match(list(read_sheets().values()), name, "sheets")
    wanted = [sheet["name"], *sheet["Pairs"]]
    stashes = [it for it in moon_stashes() if it["name"] in wanted]
    missing = [it for it in wanted if it not in [stash["name"] for stash in stashes]]
    if missing:
        raise Astray(f"no moon stash is named: {', '.join(missing)}")
    for repo in STASH_REPOS:
        if not is_clean(repo):
            raise Astray(f"the tree of {repo} is not clean; nothing was popped")
    # the oldest first, so the refs of those still to pop stay as they were read
    for it in reversed(stashes):
        if git(it["repo"], "stash", "pop", it["ref"]) is None:
            raise Astray(f"{it['name']} did not pop cleanly in {it['repo']}; look at its tree")
        print(f"popped {it['name']} ({it['repo']} {it['hash']})")
    focus.settle_stash(sheet["name"], "underway")
    focus.put({"kind": "item", "name": sheet["name"], "gist": sheet["Problem"], "body": sheet["Fix"], "impact": sheet["Impact"], "cargo": sheet["Cargo"],
               "calls": sheet["Calls"], "demos": sheet["Demos"], "proof": sheet["Proof"], "closes": sheet["Closes"],
               "stashes": [{key: it[key] for key in ("repo", "hash", "name")} for it in stashes]}, "item", say, paths=touched_files())
