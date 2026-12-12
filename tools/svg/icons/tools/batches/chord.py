"""The chord: a forged triad, three note heads stacked in thirds on one stem, with staff lines beside them. The heads
sound one after another, low to high, as an arpeggio.

Usage: python3 chord.py
"""
import math
import os
import sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..'))
from anim import fmt, group
from forge import design, build, p, keys

HEAD_X, HEAD_RX, HEAD_RY, HEAD_TILT = 10, 2.6, 1.6, -22
HEAD_YS = (19, 13, 7)


def tilted_oval(cx, cy, rx, ry, deg):
    a = math.radians(deg)
    x0, y0 = cx - rx * math.cos(a), cy - rx * math.sin(a)
    x1, y1 = cx + rx * math.cos(a), cy + rx * math.sin(a)
    return (f'M{fmt(x0)} {fmt(y0)}A{fmt(rx)} {fmt(ry)} {fmt(deg)} 1 0 {fmt(x1)} {fmt(y1)}'
            f'A{fmt(rx)} {fmt(ry)} {fmt(deg)} 1 0 {fmt(x0)} {fmt(y0)}')


HEADS = [tilted_oval(HEAD_X, y, HEAD_RX, HEAD_RY, HEAD_TILT) for y in HEAD_YS]
# the stem leaves the low head's right end and rises past the high one
STEM_X = HEAD_X + HEAD_RX * math.cos(math.radians(HEAD_TILT))
STEM = f'M{fmt(STEM_X)} {fmt(HEAD_YS[0] + HEAD_RX * math.sin(math.radians(HEAD_TILT)))}V2.5'
# staff lines between the heads, left of them and right of the stem, so none crosses a head
STAFF = ''.join(f'M3 {fmt(y)}h2.5M{fmt(STEM_X + 2.5)} {fmt(y)}H21' for y in ((HEAD_YS[0] + HEAD_YS[1]) / 2, (HEAD_YS[1] + HEAD_YS[2]) / 2))


@design('chord')
def chord(animated):
    base = [p(STAFF), p(STEM)]
    if not animated:
        return base + [p(h) for h in HEADS]
    # each head hops in turn, low to high, then all rest
    hops = []
    for i, head in enumerate(HEADS):
        start = 0.1 + i * 0.15
        hop = keys('transform', [(0, '0 0'), (start, '0 0'), (start + 0.08, '0 -0.8'), (start + 0.16, '0 0'), (1, '0 0')], 2.4, kind='translate')
        hops.append(group([p(head)], hop))
    return base + hops


if __name__ == '__main__':
    build('chord')
    print('forged chord')
