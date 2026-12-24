#!/usr/bin/env python3
"""Keeps the Moon Log: the record of a moon voyage, for the bonvoya page. Run with no arguments for usage."""
import sys

from core import cli, moonlog, speech
from core.cli import arg, many

SAY = arg("--say", help="what to speak, through Kokoro")
SHOT = "a screenshot under logs, data or tools"


def spoken(run, usual=None):
    """[run], after which its --say is spoken or, without one, the argument named [usual]."""
    def run_and_say(say=None, **given):
        run(**given)
        line = say or given.get(usual)
        if line and not speech.say_aloud(line):
            print("the voice is not listening", file=sys.stderr)
    return run_and_say


def main():
    parser = cli.parser(__doc__)
    commands = cli.Commands(parser)
    commands.add("start", moonlog.start, "begin a moon voyage", arg("focus"),
                 arg("--tokens", type=int, required=True, help="the most the voyage may use, weighted as WEIGHTS"),
                 many("--item", "an item planned at the outset"),
                 arg("--at", help="when the voyage began, as 2026-12-19T20:00:00-07:00; now when not given"))
    commands.add("begin", spoken(moonlog.begin, "gist"), "take up an item, and say its gist aloud", arg("item"), arg("gist"), SAY,
                 arg("--kind", choices=moonlog.KINDS, help="the kind of quest, shown on its card"))
    commands.add("step", moonlog.step, "record a step of the item underway", arg("text"),
                 arg("--turn", help="how the step went other than planned"), arg("--shot", help=SHOT))
    commands.add("done", spoken(moonlog.done), "finish the item underway, with the stashes that hold it", arg("note"), SAY,
                 many("--stash", "a repository whose latest stash holds the item, as server or .", metavar="REPO"),
                 arg("--shot", help=f"the vista at the end of a walk: {SHOT}"),
                 arg("--outcome", choices=moonlog.OUTCOMES, help="a pass, or a partial when a step turned, if not given"),
                 arg("--doc", help="the item's report, from the repository root, read from its card with no verdict"))
    commands.add("note", spoken(moonlog.note), "add a line to the log", arg("text"), SAY)
    commands.add("bounty", moonlog.bounty, "list a bounty written on the voyage", arg("name"), arg("gist"))
    commands.add("ask", moonlog.ask, "leave a question for the morning", arg("text"), arg("recommendation"))
    commands.add("say", moonlog.say, "reply in the voyage's exchange", arg("text"))
    commands.add("end", spoken(moonlog.end), "end the voyage", arg("summary"), arg("--first", help="what to look at first"), SAY)
    commands.add("tokens", moonlog.tokens, "count the tokens used so far")
    commands.add("replies", moonlog.replies, "read the navigator's answers", arg("moon", nargs="?"),
                 arg("--new", action="store_true", help="only what changed since the last --new, as between items"))
    cli.main(parser)


if __name__ == "__main__":
    main()
