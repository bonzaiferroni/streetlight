"""Git, in the main repository and those nested in it."""
import os
import re
import subprocess

from core.store import ROOT

# the repositories a moon stash may be kept in
STASH_REPOS = (".", "server")
# git's own message of a stash, as "On main: moon: Foo fix (with moon: Foo tests)"
MOON_STASH = re.compile(r": moon: (.*?)(?: \(with moon: .*\))?$")


def git(repo, *args):
    """What git prints in [repo], or `None` when it fails."""
    shown = subprocess.run(["git", "-C", os.path.join(ROOT, repo), *args], capture_output=True, text=True, errors="replace")
    return shown.stdout if shown.returncode == 0 else None


def moon_stashes():
    """The moon stashes of each repository, newest first, as repo, hash, ref and name."""
    found = []
    for repo in STASH_REPOS:
        for line in (git(repo, "stash", "list", "--format=%h%x09%gd%x09%gs") or "").splitlines():
            short, ref, message = line.split("\t", 2)
            named = MOON_STASH.search(message)
            if named:
                found.append({"repo": repo, "hash": short, "ref": ref, "name": named.group(1)})
    return found


def is_clean(repo):
    return git(repo, "status", "--porcelain", "--untracked-files=no") == ""


def touched_files():
    """The files changed in the tree of each repository, from the root of the main one."""
    return [path if repo == "." else f"{repo}/{path}"
            for repo in STASH_REPOS for path in (git(repo, "diff", "HEAD", "--name-only") or "").splitlines()]
