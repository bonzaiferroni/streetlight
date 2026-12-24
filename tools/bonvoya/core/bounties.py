"""The bounties of docs/bounty, each in the folder of its voyage or loose. They are found by name, so that a move breaks
no chart, and deleted once settled, since git keeps them."""
import os

from core import log
from core.repos import git
from core.store import ROOT, Astray

BOUNTIES = "docs/bounty"
SETTLED = ("done", "dropped", "complete")


def find(doc):
    """The path of the bounty that [doc] names, in whichever folder it is kept, or `None`."""
    name = os.path.basename(doc)
    return next((os.path.relpath(os.path.join(folder, name), ROOT)
                 for folder, _, files in os.walk(os.path.join(ROOT, BOUNTIES)) if name in files), None)


def past(doc):
    """The path and text of a bounty no longer in docs/bounty, as git last held it, or `None`."""
    spec = f":(glob){BOUNTIES}/**/{os.path.basename(doc)}"
    held = (git(".", "ls-tree", "-r", "--name-only", "HEAD", BOUNTIES) or "").splitlines()
    path = next((it for it in held if os.path.basename(it) == os.path.basename(doc)), None)
    commit = "HEAD"
    if not path:
        lines = (git(".", "log", "-1", "--diff-filter=D", "--name-only", "--format=%H", "--", spec) or "").split()
        if len(lines) < 2:
            return None
        commit, path = f"{lines[0]}^", lines[1]
    text = git(".", "show", f"{commit}:{path}")
    return None if text is None else (path, text)


def is_held(path):
    """Whether git holds the file at [path] as it is, so that nothing is lost with it."""
    return git(".", "ls-files", "--error-unmatch", path) is not None and git(".", "diff", "--quiet", "HEAD", "--", path) is not None


def follow(record):
    """Has the bounty of an item or voyage follow its status: deleted once settled, when git holds it as it is, and
    brought back when reopened."""
    doc = record.get("doc", "")
    if not doc.startswith(f"{BOUNTIES}/"):
        return
    found = find(doc)
    if record["status"] in SETTLED and found:
        if is_held(found):
            os.remove(os.path.join(ROOT, found))
            print(f"deleted {found}, to be committed with the work")
        else:
            print(f"{found} is kept: git does not hold it as it is, so deleting it would lose it")
        log_line("completed", [doc])
    elif record["status"] not in SETTLED and not found and (before := past(doc)):
        path, text = before
        os.makedirs(os.path.dirname(os.path.join(ROOT, path)), exist_ok=True)
        with open(os.path.join(ROOT, path), "w", encoding="utf-8") as file:
            file.write(text)
        print(f"brought back {path}")
        log_line("reopened", [doc])


def log_line(kind, docs):
    names = [os.path.splitext(os.path.basename(it))[0] for it in docs]
    log.add(kind, bounties=names)
    print(f"logged: {kind} {', '.join(names)}")


def report(kind, bounties):
    """Logs [bounties], by name, as `added` or `completed`."""
    for name in bounties:
        if not find(f"{name}.md") and not past(f"{name}.md"):
            raise Astray(f"no bounty '{name}' in {BOUNTIES}; nothing was logged")
    log_line(kind, bounties)
