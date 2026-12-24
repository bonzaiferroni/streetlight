"""The commands of a script, each given as the function it runs, whose parameters are named as its arguments are."""
import argparse
import sys

from core.store import Astray


def arg(*names, **options):
    """An argument of a command, as argparse takes it."""
    return names, options


def many(name, help=None, **options):
    """An argument that may be repeated."""
    return arg(name, action="append", default=[], help=help, **options)


def text(value):
    """What is written on the command line, or read from the input when it is `-`."""
    return sys.stdin.read().strip() if value == "-" else value


def text_of_file(path):
    """The text of the file at [path], or of the input when it is `-`."""
    if path == "-":
        return text(path)
    with open(path, encoding="utf-8") as file:
        return file.read().strip()


class Commands:
    """The commands of a script or, `within` one of them, those of the next level."""

    def __init__(self, parser, required=True):
        self.commands = parser.add_subparsers(dest="command", required=required)

    def add(self, name, run, help, *arguments):
        """Adds a command that runs [run], and returns its parser."""
        parser = self.commands.add_parser(name, help=help, description=help)
        parser.set_defaults(run=run)
        for names, options in arguments:
            parser.add_argument(*names, **options)
        return parser


def main(parser):
    """Runs the command given. One that went astray says why, and nothing more."""
    given = vars(parser.parse_args())
    run = given.pop("run")
    del given["command"]
    try:
        run(**given)
    except Astray as error:
        sys.exit(str(error))
    except KeyboardInterrupt:
        sys.exit(130)


def parser(about):
    return argparse.ArgumentParser(description=about)
