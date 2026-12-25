#!/usr/bin/env python3
"""Charts voyages for the bonvoya page, and serves it with the labs. Run with no arguments for usage."""
import functools

from core import bounties, chimes, cli, exchange, focus, harbor, rulings, sunrise, voyages
from core.cli import arg, many

VOYAGE = arg("-v", "--voyage", help="the voyage's id; the one underway when not given")
DOC = arg("--doc", help="path from the repository root")
BODY = arg("--body", type=cli.text, default="", help="markdown, or - to read it from the input")
SAY = arg("--say", help="what to speak when the voice is on, in place of the usual line")
LINKS = many("--link", nargs=2, metavar=("NAME", "PATH"), help="a page of the site that shows it")
STEPS = many("--step", "a step to reproduce it")
WAKE = (
    arg("--summary", type=cli.text, help="what the item did, in markdown, or - to read it from the input"),
    many("--demo", nargs=2, metavar=("NAME", "PATH")),
    arg("--commit", help="the commit name for the navigator"),
    arg("--delta", help="the change in size since the last commit"),
    many("--call", "a call made where the shape was uncertain"),
    many("--follow", "a bounty or note it spawned"),
    many("--quest", "a moon quest it queued, as 'Walks: Guest venue onboarding'"),
)


def chart_commands(commands):
    commands.add("show", voyages.show, "list the voyages, or one voyage's items", arg("voyage", nargs="?"))
    for status in voyages.STATUSES:
        commands.add(status, functools.partial(voyages.mark, status), f"mark an item {status}; part of its name is enough",
                     arg("item"), arg("note", nargs="?"), VOYAGE)
    commands.add("add", voyages.add, "add an item to a leg", arg("leg"), arg("item"), arg("gist"), DOC, VOYAGE)
    commands.add("link", voyages.link, "link an item to a page of the site that shows it", arg("item"), arg("name"), arg("path"), VOYAGE)
    commands.add("leg", voyages.leg, "add a leg that follows a trade route", arg("name"), arg("route"), VOYAGE)
    commands.add("new", voyages.new, "plan a voyage", arg("id"), arg("name"), arg("gist"), arg("routes", nargs="+"), DOC)
    commands.add("sail", voyages.sail, "make a voyage the one underway", arg("id"))
    commands.add("finish", voyages.finish, "mark a voyage complete", arg("id"))
    commands.add("sunrise", sunrise.sunrise, "chart and sail a voyage over the moon stashes",
                 arg("stash", nargs="*", help="stash names in the order to take them; the rest follow"))
    commands.add("log", bounties.report, "add a line to the voyage log; completing an item or voyage adds its own",
                 arg("kind", choices=("added", "completed")), arg("bounties", nargs="+", help="bounty names, as in docs/bounty"))


def focus_commands(levels):
    levels.add("parlay", focus.parlay, "the talk between bounties: what we are deciding", arg("name"), BODY, SAY,
               many("--bounty", "an open bounty, in the order the agent recommends; the first is what a greenlight sails"))
    levels.add("bounty", focus.bounty, "a bounty; its gist and document come from the voyage's item of that name", arg("name"), arg("--gist"), DOC, BODY, SAY,
               many("--sweep", "an item of the sweep"))
    levels.add("item", focus.item, "an item of the sweep, or a side quest with --side", arg("name"), arg("--gist"), BODY, SAY, LINKS, STEPS,
               many("--cargo", "a function, type or string it brings in"), many("--impact", "how the app's behavior changes"),
               many("--ask", "a question to settle, in markdown"), arg("--side", action="store_true"))
    levels.add("stash", sunrise.focus_stash, "pop a moon stash, with those paired with it, and put its review sheet on deck", arg("name"), SAY)
    levels.add("ask", focus.ask, "a question of its own, with options to choose from", arg("text"), BODY, SAY,
               many("--option", "Label: what it means"), arg("--recommend", type=int, help="the number of the option recommended"))
    levels.add("roll", focus.roll, "a section of documentation to flag, or its next version", arg("title"), SAY,
               arg("text", metavar="file", type=cli.text_of_file, help="the markdown, or - to read it from the input"),
               arg("--source", help="the file it will be carried back to"))
    levels.add("pop", focus.pop, "take off the deepest level; --done sweeps an item and leaves its wake", *WAKE,
               arg("--done", action="store_true", help="the item is swept"),
               arg("--toss", action="store_true", help="the moon stash on deck is tossed; the agent restores the tree"))
    levels.add("wake", focus.amend_wake, "amend the wake of the last item swept", *WAKE)
    levels.add("review", focus.review, "stage a review of the last item swept, when the navigator asks to revisit it", BODY, SAY)
    levels.add("where", focus.where, "mark where what is on deck lies in the realm", arg("path", nargs="+", help="a file it touches"))
    levels.add("note", focus.note, "say what the agent is doing", arg("text"))
    levels.add("clear", focus.clear, "empty the focus")


def main():
    parser = cli.parser(__doc__)
    commands = cli.Commands(parser)
    chart_commands(commands)
    focus_commands(cli.Commands(commands.add("focus", focus.show, "show the focus, or set a level of it"), required=False))
    commands.add("porthole", focus.porthole, "show a side quest in the porthole, or --clear it", arg("name", nargs="?"), arg("gist", nargs="?"), LINKS, STEPS,
                 arg("--clear", action="store_true"))
    commands.add("await", exchange.await_events, "wait for the navigator's next word from the page")
    commands.add("say", exchange.say, "reply in the porthole's exchange, played aloud while voice mode is on", arg("text"))
    commands.add("ruling", rulings.ruling, "keep a ruling on wording given in the terminal", arg("title", help="the document or section"), arg("guidance"),
                 arg("--passage", help="the words it was about"), arg("--after", help="the words that took their place"))
    commands.add("ring", chimes.play, "ring the bell once, to hear it", arg("name", choices=chimes.RINGS))
    commands.add("serve", harbor.serve, "serve the page and the labs", arg("--port", type=int, default=harbor.PORT))
    cli.main(parser)


if __name__ == "__main__":
    main()
