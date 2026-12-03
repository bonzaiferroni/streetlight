# Writes www/svg/guilloche-<name>.svg for each field named, or all of them.
import math, os, sys

ROOT = os.path.join(os.path.dirname(__file__), '../../..')


def hermite(points, d):
    """A path through [points], each tangent from [d] of a point, a third of the step to each handle."""
    out = [f'M{points[0][0]:.0f} {points[0][1]:.0f}']
    for (p0, t0), (p1, t1) in zip(zip(points, map(d, points)), zip(points[1:], map(d, points[1:]))):
        h = math.dist(p0, p1) / 3
        # relative to the segment's start, whole units: the field is drawn far larger than a unit
        rel = (t0[0] * h, t0[1] * h, p1[0] - p0[0] - t1[0] * h, p1[1] - p0[1] - t1[1] * h, p1[0] - p0[0], p1[1] - p0[1])
        out.append('c' + ' '.join(f'{v:.0f}' for v in rel))
    return ''.join(out).replace(' -', '-')


def strand(f, t0, t1, step):
    """The path of [f], a curve of t, sampled every [step] from [t0] to [t1]."""
    ts = [t0 + i * step for i in range(int((t1 - t0) / step) + 1)]
    pts = [f(t) for t in ts]
    eps = step / 50

    def tangent(p):
        t = ts[pts.index(p)]
        a, b = f(t - eps), f(t + eps)
        n = math.dist(a, b)
        return ((b[0] - a[0]) / n, (b[1] - a[1]) / n)

    return hermite(pts, tangent)


def svg(w, h, paths):
    body = '\n'.join(f'<path d="{d}"/>' for d in paths)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">\n'
            f'<g fill="none" stroke="black" stroke-width="1" vector-effect="non-scaling-stroke">\n{body}\n</g>\n</svg>\n')


def weave():
    """Braided rows, two strands each in opposite phase, swelling and pinching under a slow warp."""
    w, h, gap, wave = 1800, 600, 30, 120

    def warp(x, y):
        # a slow swell across the field, and a lean that turns with it
        return (x + 40 * math.sin(y / 170 + x / 520),
                y + 60 * math.sin(x / 300 + 1.3 * math.sin(y / 210)))

    def swell(x, y):
        return .35 + .65 * (.5 + .5 * math.sin(x / 260 - y / 190) * math.cos(x / 410 + y / 330))

    paths = []
    for row in range(-3, int(h / gap) + 4):
        y0 = row * gap
        for phase in (0, math.pi):
            def f(x, y0=y0, phase=phase):
                a = gap * .9 * swell(x, y0)
                return warp(x, y0 + a * math.sin(2 * math.pi * x / wave + phase + row * .5))
            paths.append(strand(f, -wave, w + wave, wave / 2))
    return svg(w, h, paths)


FIELDS = {'weave': weave}

for name in sys.argv[1:] or FIELDS:
    path = os.path.join(ROOT, f'www/svg/guilloche-{name}.svg')
    open(path, 'w').write(FIELDS[name]())
    print(path, os.path.getsize(path))
