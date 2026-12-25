"""Cutting a passage out of markdown, as it was selected on the page, where the marks are not seen."""
import re

from core.store import Astray

# the marks the page does not show: those that open a line, those around words, and where a link goes
MARKS = re.compile(r"^[ \t]*(?:#{1,6} |[*-] |\d+\. )|\*\*|(?<!\w)\*(?=[^*\s])|(?<=[^*\s])\*(?!\w)|`|\[(?=[^\]]+\]\()|\]\([^)]+\)", re.M)
SEAM = "\0"


def cut(source, start, passage):
    """[source] without [passage], which begins after [start] characters of the text shown, not counting spaces."""
    hidden = {i for mark in MARKS.finditer(source) for i in range(*mark.span())}
    shown = [i for i, it in enumerate(source) if i not in hidden and not it.isspace()]
    wanted = "".join(passage.split())
    taken = shown[start:start + len(wanted)]
    if not wanted or "".join(source[i] for i in taken) != wanted:
        raise Astray("that passage cannot be cut")
    first, last = taken[0], taken[-1]
    lines, at = [], 0
    for line in source.split("\n"):
        length = len(line)
        if at <= last and first < at + length:
            # the marks stay, so that what is left of a bold passage is still bold
            kept = [it if i in hidden or not first <= i <= last else SEAM for i, it in enumerate(line, at)]
            has_words = any(it != SEAM and i not in hidden and not it.isspace() for i, it in enumerate(kept, at))
            line = sewn("".join(kept)) if has_words else None
        at += length + 1
        lines.append(line)
    text = "\n".join(it for it in lines if it is not None)
    return re.sub(r"\n{3,}", "\n\n", text).strip("\n")


def sewn(line):
    """[line] with its seams closed, and the marks around nothing gone."""
    line = re.sub(f"{SEAM}+", SEAM, line)
    line = re.sub(rf"\*\*{SEAM}\*\*|`{SEAM}`|\[{SEAM}\]\([^)]+\)|(?<!\*)\*{SEAM}\*(?!\*)", SEAM, line)

    def close(seam):
        before, after = line[:seam.start()], line[seam.end():]
        is_opening = not before or re.search(r"(^|\s)(\*{1,2}|`|\[)$|^\s*(#+|[*-]|\d+\.)$", before)
        is_closing = not after or re.match(r"[.,;:!?)]|(\*{1,2}|`|\])(\W|$)", after)
        if is_opening and re.search(r"^\s*(#+|[*-]|\d+\.)$", before):
            return " "
        return "" if is_opening or is_closing or not re.search(r"\s", seam[0]) else " "

    return re.sub(rf"[ \t]*{SEAM}[ \t{SEAM}]*", close, line)
