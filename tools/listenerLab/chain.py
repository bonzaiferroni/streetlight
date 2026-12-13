"""The note listener's chain, ported from Kotlin so a change can be tried on dumps before it is written there.

frames -> line (melodyLineOf) -> spans (listenedSpansOf) -> notes on the grid (listenedNotesOf).
Each stage takes a dict of settings so a variant overrides only what it changes.
"""
import math
import statistics

BASE = dict(
    min_confidence=0.8, min_rms=0.01, quiet_share=0.2,          # melodyLineOf / voicedSemitone
    spread=1.0, onset_change=0.5, max_gap=0.12, min_note=0.1,   # listenedSpansOf
    scale_snap=True,                                            # snapMidi
    legato_gap=0.0,                                             # spans: a gap up to this joins a note to the next
    lead=0.0,                                                   # spans: a start moved this much earlier
    onset_reach=0.0,                                            # spans: a start moved to an onset this far before
    settle=0.0,                                                 # spans: share of a note's frames its pitch skips
)
C_MAJOR = {0, 2, 4, 5, 7, 9, 11}


def line_of(dump, s):
    """A midi value per frame, NaN where the frame is unvoiced, quiet or out of range."""
    quiet = max(s["min_rms"], dump["loudRms"] * s["quiet_share"])
    out = []
    for f in dump["frames"]:
        if f["hertz"] is None or f["confidence"] < s["min_confidence"] or f["rms"] < quiet:
            out.append(math.nan)
            continue
        m = 69 + 12 * math.log2(f["hertz"] / 440)
        out.append(m if dump["rangeLow"] <= round(m) <= dump["rangeHigh"] else math.nan)
    return out


def spans_of(dump, line, s):
    """(start, end, median midi) spans in recording seconds, as listenedSpansOf cuts them."""
    fr = dump["frames"]
    t0, hop = fr[0]["seconds"], fr[1]["seconds"] - fr[0]["seconds"]
    sec = lambda i: t0 + i * hop
    onsets = {round((o - t0) / hop) for o in dump["onsets"]}
    spans, cur, first, gap = [], [], 0, None

    def close(nxt):
        if cur and sec(nxt) - sec(first) >= s["min_note"]:
            spans.append((sec(first), sec(nxt), statistics.median(cur[int(len(cur) * s["settle"]):])))
        cur.clear()

    for i, m in enumerate(line):
        if math.isnan(m):
            gap = i if gap is None else gap
            if sec(i) - sec(gap) > s["max_gap"]:
                close(gap)
            continue
        gap = None
        drift = abs(m - statistics.median(cur)) if cur else 0.0
        if (i in onsets and drift > s["onset_change"]) or drift > s["spread"]:
            close(i)
        if not cur:
            first = i
        cur.append(m)
    close(gap if gap is not None else len(line))
    return spans


def snap_midi(m, s):
    if not s["scale_snap"]:
        return round(m)
    return min((k for k in range(int(m) - 2, int(m) + 3) if k % 12 in C_MAJOR), key=lambda k: abs(k - m))


def notes_of(dump, spans, s):
    """(start, end, midi) in recording seconds, each snapped to the dump's time grid as listenedNotesOf places them."""
    spt, snap, start = dump["secondsPerTick"], dump["snapTicks"], dump["startSeconds"]
    tick = lambda t: round((t - start) / spt / snap) * snap
    notes, end = [], -10 ** 9
    for a, b, m in spans:
        lo, hi = max(end, tick(a)), tick(b)
        if hi <= lo:
            continue
        notes.append((start + lo * spt, start + hi * spt, snap_midi(m, s)))
        end = hi
    return notes


def legato_of(spans, s):
    """Each span held on to the next when the silence between them is under legato_gap seconds."""
    return [(a, nxt[0] if nxt and nxt[0] - b <= s["legato_gap"] else b, m)
            for (a, b, m), nxt in zip(spans, spans[1:] + [None])]


def anchored_of(dump, spans, s):
    """Each span started at the last onset up to onset_reach before it, else lead seconds earlier, never before the
    span ahead of it starts."""
    out, floor = [], -1.0
    for a, b, m in spans:
        near = [o for o in dump["onsets"] if a - s["onset_reach"] <= o <= a + 0.02]
        start = max(near[0] if near else a - s["lead"], floor)
        out.append((start, b, m))
        floor = start + 0.05
    return out


def run(dump, frames=None, **overrides):
    """The line, spans and notes of [dump], read from [frames] in place of its own when given."""
    s = {**BASE, **overrides}
    line = line_of({**dump, "frames": frames} if frames else dump, s)
    spans = legato_of(anchored_of(dump, spans_of(dump, line, s), s), s)
    return line, spans, notes_of(dump, spans, s)
